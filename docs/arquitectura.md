# Arquitectura

## 1. Contexto (C4 nivel 1)

```mermaid
flowchart TB
    op([Operador del banco<br/>rol ADMIN])
    cli([Cliente del banco<br/>rol CLIENTE])
    sis[Sistema Banca<br/>clientes, cuentas, movimientos, reportes]
    op -- "gestiona clientes y cuentas, registra movimientos" --> sis
    cli -- "consulta sus cuentas, movimientos y estado de cuenta" --> sis
```

## 2. Contenedores (C4 nivel 2)

```mermaid
flowchart LR
    subgraph borde [Borde]
        G[Gateway<br/>Nginx: TLS, rate limit, ruteo<br/>en AWS: ALB + WAF opcional]
    end
    subgraph clientes [cliente-service]
        CS[API REST<br/>Spring Boot 4 · Java 21]
        OR[Outbox relay<br/>FOR UPDATE SKIP LOCKED]
    end
    subgraph cuentas [cuenta-service]
        AS[API REST<br/>Spring Boot 4 · Java 21]
        CO[Consumidor Kafka<br/>idempotente]
    end
    DB1[(clientes_db<br/>persona, cliente, operador, outbox_evento)]
    DB2[(cuentas_db<br/>cuenta, movimiento, cliente_snapshot,<br/>idempotencia, evento_procesado)]
    K{{Kafka<br/>clientes.v1.eventos<br/>3 particiones, key = clienteId}}
    DLT{{clientes.v1.eventos.DLT}}

    G -->|/api/auth, /api/clientes, /api/seguridad| CS
    G -->|/api/cuentas, /api/movimientos, /api/reportes| AS
    CS --> DB1
    OR --> DB1
    OR -->|CloudEvents JSON| K
    K --> CO
    CO --> DB2
    CO -.->|no recuperable| DLT
    AS -->|pool escritura| DB2
    AS -->|pool lectura readOnly| DB2
```

| Decisión | Motivo |
|---|---|
| Base de datos por servicio | Autonomía de despliegue y de esquema; ningún servicio lee tablas ajenas. |
| Comunicación solo por eventos | El enunciado pide asincronía. Además, cuenta-service sigue operando si cliente-service está caído. |
| Réplica local `cliente_snapshot` | Validar al abrir cuentas y armar el reporte sin llamadas síncronas (consistencia eventual documentada). |
| JWT validado localmente | cuenta-service verifica la firma con la llave pública montada como secreto: no consulta a cliente-service en cada petición. |
| Gateway como única entrada | Los servicios no publican puertos. TLS, límites de tamaño y de frecuencia se aplican en un solo lugar, igual que el ALB en AWS. |

## 3. Componentes: hexagonal por servicio (C4 nivel 3)

Cada servicio son cuatro módulos Maven. La dirección de las dependencias es siempre hacia el dominio:

```mermaid
flowchart LR
    subgraph boot [boot]
        B[main · ensamblaje de beans<br/>application.yml · Flyway<br/>tests de integración y Karate]
    end
    subgraph infra [infrastructure]
        IN[adapter.in<br/>REST · Kafka]
        OUT[adapter.out<br/>JPA · Outbox · JWT · seguridad]
    end
    subgraph app [application]
        UC[Casos de uso<br/>puertos in / out]
    end
    subgraph dom [domain]
        D[Entidades · value objects<br/>eventos · excepciones selladas]
    end
    B --> IN & OUT
    IN -->|puertos de entrada| UC
    OUT -.->|implementa puertos de salida| UC
    UC --> D
```

| Módulo | Contiene | Depende de |
|---|---|---|
| `*-domain` | `Cliente`, `Persona`, `Cuenta`, `Movimiento`, value objects (`Dinero`, `NumeroCuenta`, `Identificacion`, `Telefono`), eventos `sealed`, excepciones `sealed` | Nada (Java puro) |
| `*-application` | Un puerto de entrada por caso de uso (`RegistrarMovimientoUseCase`, `GenerarReporteUseCase`…), puertos de salida (`CuentaRepositoryPort`, `IdempotenciaPort`, `UnidadDeTrabajoPort`…), comandos y resultados como `record` | domain |
| `*-infrastructure` | Controladores y DTO, entidades JPA y repositorios, consumidor y relay Kafka, emisor de JWT | application, chassis |
| `*-boot` | `main`, ensamblaje de los casos de uso como `@Bean` (la capa de aplicación queda sin anotaciones de Spring), migraciones, pruebas de integración y Karate | todos |

`ArquitecturaTest` (ArchUnit) hace cumplir estas reglas:

- El dominio no importa Spring, JPA ni Jakarta.
- La aplicación no conoce frameworks.
- Los adaptadores de salida no conocen los de entrada.
- Los controladores solo usan puertos.
- No hay consultas dinámicas.
- No hay ciclos entre paquetes.

`platform/chassis-starter` es un *Microservice Chassis*: una autoconfiguración con lo transversal y sin negocio. Incluye:

- errores RFC 9457 y manejo global de excepciones;
- resource server JWT con respuestas 401/403 en ProblemDetail;
- filtro JWE;
- enmascaramiento Jackson;
- correlation id;
- paginación con lista blanca de orden;
- límite de tamaño de cuerpo;
- logs JSON enmascarados.

## 4. Secuencias

### 4.1 Registrar un movimiento (F2/F3)

```mermaid
sequenceDiagram
    autonumber
    participant C as Cliente HTTP
    participant API as MovimientoController
    participant UC as MovimientoService
    participant DB as cuentas_db
    C->>API: POST /api/movimientos<br/>Idempotency-Key: k
    API->>UC: registrar(comando, k)
    UC->>DB: BEGIN
    UC->>DB: SELECT idempotencia (sujeto, k)
    alt clave ya usada con el mismo cuerpo
        DB-->>UC: movimiento original
        UC-->>API: resultado original
        API-->>C: 201 + Idempotent-Replayed: true
    else clave usada con otro cuerpo
        API-->>C: 422 IDEMPOTENCY_KEY_REUSED
    else clave nueva
        UC->>DB: SELECT cuenta … FOR UPDATE (lock_timeout 3 s)
        Note over UC: Cuenta.registrarMovimiento(valor)<br/>propiedad (IDOR), cuenta activa,<br/>saldo + valor ≥ 0
        alt saldo insuficiente
            UC->>DB: ROLLBACK
            API-->>C: 422 "Saldo no disponible"
        else
            UC->>DB: UPDATE cuenta · INSERT movimiento · INSERT idempotencia
            UC->>DB: COMMIT
            API-->>C: 201 + Location
        end
    end
```

El bloqueo pesimista serializa los movimientos de **una** cuenta; las cuentas distintas no compiten. La prueba de
integración lanza 20 retiros concurrentes de 100 sobre una cuenta con 1000: se aplican exactamente 10 y la cuenta
termina en 0.

### 4.2 Alta de cliente y propagación (outbox)

```mermaid
sequenceDiagram
    autonumber
    participant A as Admin
    participant CS as cliente-service
    participant DB1 as clientes_db
    participant R as Outbox relay
    participant K as Kafka
    participant AS as cuenta-service
    participant DB2 as cuentas_db
    A->>CS: POST /api/clientes
    CS->>DB1: INSERT persona, cliente, outbox_evento (una transacción)
    CS-->>A: 201 (aunque Kafka esté caído)
    loop cada 1 s
        R->>DB1: SELECT … WHERE publicado_en IS NULL FOR UPDATE SKIP LOCKED
        R->>K: send(key = clienteId, CloudEvent) acks=all, idempotente
        R->>DB1: UPDATE publicado_en
    end
    K->>AS: ClienteCreado
    AS->>DB2: INSERT evento_procesado (si ya existe → descartar)<br/>UPSERT cliente_snapshot si version > actual
    Note over AS: Desde aquí POST /api/cuentas para ese cliente responde 201<br/>(antes: 422 CLIENTE_NO_DISPONIBLE)
```

- **Entrega al menos una vez** de extremo a extremo; el consumidor la vuelve **efectivamente una vez** con
  `evento_procesado`.
- La clave `clienteId` garantiza el orden por cliente dentro de la partición. Aun así, la versión del agregado
  protege contra reordenamientos tras un reintento.
- Si Kafka cae, los eventos se acumulan en `outbox_evento` y se publican al volver. Esto se probó deteniendo el
  broker durante una corrida completa de la colección Postman.

### 4.3 Autenticación

```mermaid
sequenceDiagram
    participant U as Usuario
    participant CS as cliente-service
    participant AS as cuenta-service
    U->>CS: POST /api/auth/token {usuario, contrasena}
    CS->>CS: rate limit · bcrypt · intentos fallidos (5 → bloqueo 15 min)
    CS-->>U: JWT RS256 (sub = clienteId, roles, iss, aud, exp 15 min)
    U->>AS: GET /api/cuentas  Authorization: Bearer …
    AS->>AS: verifica firma con la llave pública, iss, aud y exp
    AS-->>U: solo las cuentas cuyo clienteId == sub
```

## 5. Patrones aplicados

| Patrón | Dónde |
|---|---|
| Hexagonal (Ports & Adapters) | Módulos por servicio y puertos `port.in` / `port.out` |
| Repository | `CuentaRepositoryPort` → `CuentaPersistenceAdapter` (Spring Data JPA) |
| Unit of Work | `UnidadDeTrabajoPort`: la aplicación define el límite transaccional sin depender de Spring |
| Factory | `Cliente.crear`, `Cuenta.abrir`, `Cuenta.registrarMovimiento` (la cuenta es la raíz del agregado y crea sus movimientos) |
| Value Object | `Dinero`, `NumeroCuenta`, `Identificacion`, `Telefono`, `Descripcion` (records con invariantes) |
| Domain Events | `sealed interface ClienteEvento` → `ClienteCreado`, `ClienteActualizado`, `ClienteEliminado` |
| Strategy (exhaustiva) | `switch` sobre las excepciones `sealed` del dominio → estado HTTP; el compilador obliga a mapear cada nueva |
| Transactional Outbox | `outbox_evento` + `OutboxRelay` |
| Idempotent Consumer | `evento_procesado` + versión del snapshot |
| Idempotency Key | `idempotencia` (sujeto, clave, huella SHA-256) |
| Circuit Breaker · Bulkhead · Rate Limiter | Resilience4j: envío a Kafka, reportes y login |
| Dead Letter Channel | `clientes.v1.eventos.DLT` con cabeceras de la excepción |
| CQRS-lite | Reporte con proyección a records sobre el pool de lectura |
| Microservice Chassis | `platform/chassis-starter` |
| Specification | Filtros de movimientos con Criteria API parametrizado |
