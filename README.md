# Banca Microservicios — Clientes, Cuentas y Movimientos

Solución a la prueba técnica de microservicios bancarios: **cliente-service** (Persona, Cliente) y
**cuenta-service** (Cuenta, Movimiento, Reportes), comunicados de forma **asíncrona con Kafka**.

Java 21 · Spring Boot 4.2 · Arquitectura hexagonal · PostgreSQL 16 · Kafka (KRaft) · Docker · Terraform (AWS EKS)

| Funcionalidad | Estado | Dónde verlo |
|---|---|---|
| F1 CRUD `/clientes`, CRU `/cuentas` y `/movimientos` | ✅ | Postman carpetas 01–03, [API](#api) |
| F2 Movimientos ± actualizan el saldo y quedan registrados | ✅ | `Cuenta.registrarMovimiento`, Postman 03 |
| F3 Retiro sin saldo → **"Saldo no disponible"** | ✅ | HTTP 422 `SALDO_NO_DISPONIBLE`, Postman 05 |
| F4 `/reportes?fecha=<rango>&cliente=<id>` en JSON | ✅ | Postman 04, [`docs/funcional.md`](docs/funcional.md#reporte-estado-de-cuenta-f4) |
| F5 Prueba unitaria de la entidad Cliente | ✅ | [`ClienteTest`](cliente-service/cliente-domain/src/test/java/com/banca/cliente/domain/model/ClienteTest.java) (+ más de 40 clases de prueba unitaria) |
| F6 Pruebas de integración | ✅ | `ClienteApiIT`, `CuentaApiIT` (Testcontainers: Postgres + Kafka reales) |
| F7 Despliegue en contenedores | ✅ | `docker compose up`, imágenes multi-stage; Helm + Terraform para EKS |
| Comunicación asíncrona | ✅ | Outbox → Kafka → consumidor idempotente ([`docs/eventos.md`](docs/eventos.md)) |
| Karate junto a todos los tests | ✅ | `./mvnw verify` (features en `*-boot/src/test/resources/karate`) |
| `BaseDatos.sql` · colección Postman | ✅ | [`db/BaseDatos.sql`](db/BaseDatos.sql) · [`postman/`](postman) |

---

## Contenido

- [Arquitectura](#arquitectura)
- [Inicio rápido](#inicio-rápido)
- [Casos de uso del enunciado](#casos-de-uso-del-enunciado)
- [API](#api)
- [Pruebas](#pruebas)
- [Base de datos y `BaseDatos.sql`](#base-de-datos-y-basedatossql)
- [Seguridad](#seguridad)
- [Rendimiento, escalabilidad y resiliencia](#rendimiento-escalabilidad-y-resiliencia)
- [Calidad](#calidad)
- [Despliegue en AWS](#despliegue-en-aws)
- [Supuestos sobre el enunciado](#supuestos-sobre-el-enunciado)
- [Estructura del repositorio](#estructura-del-repositorio)
- [Documentación adicional](#documentación-adicional)

---

## Arquitectura

```mermaid
flowchart LR
    U[Postman / Karate / k6] -- HTTPS :8443 --> G[Gateway Nginx<br/>TLS · rate limit · ruteo]
    G -- /api/clientes, /api/auth --> CS[cliente-service<br/>Persona, Cliente, JWT]
    G -- /api/cuentas, /api/movimientos, /api/reportes --> AS[cuenta-service<br/>Cuenta, Movimiento, Reporte]
    CS -- JDBC/TLS --> DB1[(clientes_db)]
    AS -- JDBC/TLS escritura + lectura --> DB2[(cuentas_db)]
    CS -- Outbox relay --> K{{Kafka<br/>clientes.v1.eventos}}
    K -- ClienteCreado / Actualizado / Eliminado --> AS
    K -. errores no recuperables .-> DLT{{clientes.v1.eventos.DLT}}
```

- **Base de datos por servicio** (`clientes_db`, `cuentas_db`); ningún servicio lee la base del otro.
- **Sin llamadas síncronas entre servicios.** cliente-service publica los cambios de clientes con el patrón
  *Transactional Outbox*. cuenta-service mantiene una réplica local de lectura (`cliente_snapshot`), que usa para
  validar al abrir cuentas y para armar el reporte.
- **Seguridad de extremo a extremo:**
  - JWT RS256 emitido por cliente-service y validado por ambos servicios con la llave pública.
  - TLS en el borde, hacia Postgres y hacia Kafka.
  - Chequeo de propiedad contra IDOR.
- **Hexagonal por servicio** en módulos Maven `domain` → `application` → `infrastructure` → `boot`. Las reglas de
  dependencia las verifica ArchUnit.

Detalle en [`docs/arquitectura.md`](docs/arquitectura.md): diagramas C4, componentes y secuencias.

---

## Inicio rápido

**Requisitos:** Docker Engine 27.4+ con Compose 2.31+ (Docker Desktop actual) y unos 3 GB de RAM libres.
No hace falta Java ni Maven para levantar la solución: se compila dentro de la imagen.

```bash
docker compose up -d --build --wait
```

El primer arranque compila ambos servicios (unos 3–5 min). Luego:

| Qué | Dónde |
|---|---|
| API (gateway TLS) | `https://localhost:8443/api/...` |
| Swagger UI | https://localhost:8443/docs/clientes/swagger-ui.html · https://localhost:8443/docs/cuentas/swagger-ui.html |
| Usuario administrador | `admin` / contraseña generada al primer arranque: `scripts/dev/admin-password.ps1` (o `.sh`) |
| Clientes de los casos de uso | se crean con la colección Postman; inician sesión con su identificación y contraseña (1234, 5678, 1245) |

El puerto se cambia con `GATEWAY_PORT` en un archivo `.env` (ver [`.env.example`](.env.example)).

**Secretos.** No hay secretos en el repositorio. El contenedor `cert-init` genera en el volumen `secretos`:

- una CA local y los certificados TLS del gateway, Postgres y Kafka;
- las llaves RSA de JWT y JWE;
- contraseñas aleatorias para cada usuario de base de datos y para el administrador.

Cada contenedor monta solo su subcarpeta.

**TLS local.** El gateway presenta un certificado firmado por esa CA local. Para confiar en él:

```bash
docker compose exec gateway cat /etc/nginx/tls/ca.crt > banca-ca.crt
curl --cacert banca-ca.crt https://localhost:8443/api/seguridad/jwks   # en Windows agrega --ssl-no-revoke
```

En Postman, agrega `banca-ca.crt` en *Settings → Certificates → CA Certificates* o desactiva *SSL certificate
verification* solo para esta prueba.

**Postman / Newman**

1. Importa [`postman/banca-microservicios.postman_collection.json`](postman/banca-microservicios.postman_collection.json)
   y el environment [`postman/local.postman_environment.json`](postman/local.postman_environment.json).
2. Asigna `adminContrasena` en el environment.
3. Ejecuta la colección completa con el *Collection Runner*. Corre en orden y los requests dependen entre sí.

O desde la terminal, sin instalar nada además de Node:

```powershell
scripts/e2e/newman.ps1
```

```bash
scripts/e2e/newman.sh
```

La colección ejecuta 65 requests y 238 aserciones. Verifica TLS con la CA local, sin `--insecure`, y se puede repetir
sobre la misma base: si las cuentas del enunciado ya existen, usa un sufijo.

**Apagar**: `docker compose down` (conserva datos) o `docker compose down -v` (borra datos y secretos).

---

## Casos de uso del enunciado

La colección Postman los ejecuta en el orden del enunciado y valida cada saldo:

| Caso | Resultado verificado |
|---|---|
| 1. Clientes Jose Lema, Marianela Montalvo, Juan Osorio | 201, contraseña nunca devuelta, identificación y teléfono enmascarados |
| 2. Cuentas 478758, 225487, 495878, 496825 | 201 con saldo disponible = saldo inicial |
| 3. Cuenta corriente 585545 para Jose Lema | 201 |
| 4. Movimientos | 478758 → **1425**, 225487 → **700**, 495878 → **150**, 496825 → **0** |
| 5. Estado de cuenta de Marianela Montalvo | filas 225487 (+600 → 700) y 496825 (−540 → 0) |

Los movimientos toman la fecha del servidor; por eso la colección pide el reporte del día. Las fechas exactas del
ejemplo (10/2/2022 y 8/2/2022) están sembradas en [`BaseDatos.sql`](db/BaseDatos.sql):

```
GET /api/reportes?fecha=2022-02-01,2022-02-10&cliente=22222222-2222-4222-8222-222222222222&formato=plano
```

```json
[
  {"fecha":"2022-02-10","cliente":"Marianela Montalvo","numeroCuenta":"225487","tipo":"Corriente",
   "saldoInicial":100.00,"estado":true,"movimiento":600.00,"saldoDisponible":700.00},
  {"fecha":"2022-02-08","cliente":"Marianela Montalvo","numeroCuenta":"496825","tipo":"Ahorros",
   "saldoInicial":540.00,"estado":true,"movimiento":-540.00,"saldoDisponible":0.00}
]
```

---

## API

Base: `https://{servidor}:{puerto}/api`. Errores en formato **ProblemDetail (RFC 9457)** con un `code` estable y el
`correlationId` de la petición.

| Verbo | Ruta | Rol | Descripción |
|---|---|---|---|
| POST | `/auth/token` | público | Login (identificación o usuario + contraseña) → JWT de 15 min. Bloqueo tras 5 intentos fallidos. |
| GET | `/seguridad/jwks` | público | Llaves públicas: firma JWT y cifrado JWE. |
| POST | `/clientes` | ADMIN | Alta → 201 + `Location`. |
| GET | `/clientes` · `/clientes/{clienteId}` · `/clientes/me` | ADMIN / dueño | Paginado (`page`, `size`, `sort=nombre\|creadoEn`). |
| PUT · PATCH | `/clientes/{clienteId}` | ADMIN · ADMIN / dueño | Reemplazo · parcial (`application/merge-patch+json`; el propio cliente solo cambia dirección, teléfono y contraseña). `If-Match` opcional → 412. |
| DELETE | `/clientes/{clienteId}` | ADMIN | Borrado lógico → 204. cuenta-service inactiva sus cuentas por evento. |
| POST | `/cuentas` | ADMIN | Apertura. Valida contra la réplica local del cliente. |
| GET | `/cuentas?clienteId=` · `/cuentas/{numeroCuenta}` | ADMIN / dueño | Un cliente solo ve sus cuentas. |
| PUT · PATCH | `/cuentas/{numeroCuenta}` | ADMIN | Tipo y estado. El saldo inicial es inmutable. |
| POST | `/movimientos` | ADMIN / dueño | Header **`Idempotency-Key`** (UUID) obligatorio. Valor con signo: `+` depósito, `−` retiro. |
| GET | `/movimientos?numeroCuenta=&fechaInicio=&fechaFin=` · `/movimientos/{id}` | ADMIN / dueño | Paginado (`sort=fecha\|valor`). |
| PUT · PATCH | `/movimientos/{id}` | ADMIN | Solo la descripción (los montos son inmutables). |
| POST | `/movimientos/{id}/reverso` | ADMIN | Movimiento compensatorio; un único reverso por movimiento. |
| GET | `/reportes?fecha=AAAA-MM-DD,AAAA-MM-DD&cliente={clienteId}` | ADMIN / dueño | Estado de cuenta. También `fechaInicio`/`fechaFin`, y `formato=anidado` (por defecto) o `plano`. |

Códigos de error principales:

| HTTP | `code` | Cuándo |
|---|---|---|
| 400 | `VALIDACION`, `SOLICITUD_INVALIDA`, `DATO_INVALIDO` | Entrada inválida, campos desconocidos, orden no permitido, rango de fechas inválido |
| 401 / 403 | `NO_AUTENTICADO` / `ACCESO_DENEGADO` | Sin token o token inválido / rol insuficiente |
| 404 | `*_NO_ENCONTRADO(A)` | No existe **o no es del usuario** (no se confirma la existencia de recursos ajenos) |
| 409 | `CUENTA_DUPLICADA`, `MOVIMIENTO_YA_REVERTIDO`, `RECURSO_OCUPADO` | Conflictos de unicidad o concurrencia |
| 412 | `VERSION_DESACTUALIZADA` | `If-Match` con un ETag viejo |
| 422 | **`SALDO_NO_DISPONIBLE`**, `CUENTA_INACTIVA`, `CLIENTE_NO_DISPONIBLE`, `IDEMPOTENCY_KEY_REUSED` | Reglas de negocio |
| 429 / 503 | — / `CAPACIDAD_AGOTADA` | Rate limit del gateway / bulkhead de reportes (con `Retry-After`) |

```json
{
  "type": "about:blank",
  "title": "Operacion no procesable",
  "status": 422,
  "detail": "Saldo no disponible",
  "code": "SALDO_NO_DISPONIBLE",
  "timestamp": "2026-12-03T06:47:41.095Z",
  "correlationId": "84a5cdc2-abb8-4f68-8868-458d3015045c"
}
```

Contratos OpenAPI exportados en [`docs/openapi/`](docs/openapi). Reglas de negocio completas en
[`docs/funcional.md`](docs/funcional.md).

---

## Pruebas

Requieren JDK 21+ (el proyecto compila con `--release 21`) y Docker para Testcontainers.

```bash
./mvnw verify          # todo: unitarias, ArchUnit, integración (Postgres y Kafka reales) y Karate
./mvnw test            # solo unitarias (rápidas; es lo que corre el gate antes de cada commit)
```

| Nivel | Qué cubre | Ubicación |
|---|---|---|
| Unitarias (F5) | Entidades y value objects del dominio: `ClienteTest` (hereda de Persona, alta con evento, modificación con control de versión, bloqueo por intentos fallidos, borrado lógico con evento) y `CuentaTest` (saldo insuficiente, cuenta inactiva, signo del movimiento, reverso). Además, casos de uso con dobles y adaptadores. | `*-domain`, `*-application`, `*-infrastructure` |
| Arquitectura | Dependencias entre capas, sin ciclos y sin SQL concatenado | `ArquitecturaTest` |
| Integración (F6) | API completa con Postgres y Kafka en contenedores. Cubre outbox → Kafka → snapshot, 20 retiros concurrentes sobre la misma cuenta (exactamente 10 aplicados y 10 rechazados), idempotencia, IDOR, DLT, reporte y ruteo al pool de lectura. | `ClienteApiIT`, `CuentaApiIT` |
| Karate | Casos de uso del enunciado, F3, idempotencia, IDOR, reverso y validaciones. Corren en `verify` junto a todo lo demás. | `*-boot/src/test/resources/karate` |
| Anti-inyección | Payloads de SQLi, CRLF y overposting → 400 sin efecto en la base | `CuentaApiIT`, Karate, Postman 06 |
| E2E | Colección Postman contra el stack Docker | `scripts/e2e/newman.*` |
| Carga | k6 sobre `POST /movimientos` con verificación de integridad de saldos | `scripts/perf/k6.*`, [`perf/k6`](perf/k6) |
| Infraestructura | `terraform validate`, tflint, `helm lint`, kubeconform (esquemas de Kubernetes y CRD) y Trivy, en contenedores y sin credenciales | [`scripts/iac/validate.sh`](scripts/iac/validate.sh) |

Cobertura unitaria (JaCoCo, mínimo exigido del 80 % de líneas y ramas por módulo): dominio y aplicación sobre el 93 %.

Resultado de k6 en local, a 40 movimientos/s a través del gateway TLS:

- p95 = 47 ms y p99 = 117 ms, con 0 % de errores.
- En las 20 cuentas, saldo final = saldo inicial + suma de movimientos.

---

## Base de datos y `BaseDatos.sql`

- Cada servicio crea su esquema con **Flyway** al arrancar. Usa un usuario *owner* para el DDL y un usuario de
  aplicación que solo tiene permisos de lectura y escritura de datos (DML).
- [`db/BaseDatos.sql`](db/BaseDatos.sql) es el entregable consolidado: crea `clientes_db` y `cuentas_db`, sus
  esquemas y los datos de los casos de uso 1–5. Las contraseñas van en bcrypt y los movimientos llevan las fechas del
  ejemplo.
- El archivo **se genera** desde las migraciones Flyway y [`db/semilla/`](db/semilla), así nunca se desincroniza del
  esquema real. CI falla si queda desactualizado.

```bash
psql -h localhost -U postgres -f db/BaseDatos.sql   # cargarlo en un PostgreSQL 16 propio
scripts/db/generate-basedatos.sh                     # regenerarlo
scripts/db/generate-basedatos.sh --check             # verificar que está al día
```

Datos sembrados:

| Cliente | `clienteId` | Identificación | Contraseña |
|---|---|---|---|
| Jose Lema | `11111111-1111-4111-8111-111111111111` | 1000000001 | 1234 |
| Marianela Montalvo | `22222222-2222-4222-8222-222222222222` | 1000000002 | 5678 |
| Juan Osorio | `33333333-3333-4333-8333-333333333333` | 1000000003 | 1245 |

Modelo: `persona` ← `cliente` (herencia JPA `JOINED`: Persona maneja su PK y Cliente la hereda); `cuenta` →
`movimiento`. Las PK internas son `BIGINT` por secuencia y nunca se exponen. La API usa identificadores opacos
(`clienteId` y `movimientoId` como UUID; el número de cuenta es la clave natural). El dinero va en `NUMERIC(19,2)`
y `BigDecimal`. Las restricciones `CHECK` son una segunda línea de defensa: saldo ≥ 0 y signo coherente con el tipo.

---

## Seguridad

| Control | Implementación |
|---|---|
| Autenticación | JWT RS256 de 15 min emitido por cliente-service. Se valida `iss`, `aud` y `exp`, y el algoritmo es fijo. Bloqueo tras 5 intentos fallidos y rate limit de login. |
| Autorización / IDOR | Roles `ADMIN` y `CLIENTE`. La regla de propiedad vive en la capa de aplicación (`cuenta.clienteId == token.sub`). Lo ajeno responde **404**. |
| Cifrado en tránsito | TLS 1.2/1.3 en el gateway, `sslmode=verify-full` hacia Postgres y SSL hacia Kafka. **JWE opcional** del payload (RSA-OAEP-256 + A256GCM): `JWE_ENABLED=true` y [`scripts/dev/jwe-demo.mjs`](scripts/dev/jwe-demo.mjs). |
| Datos sensibles | Contraseñas en bcrypt. Identificación y teléfono enmascarados en las respuestas, en `toString()` y en los logs JSON, que además pasan por un filtro de respaldo. Los eventos no llevan PII. |
| Anti-inyección | Solo JPQL y Criteria parametrizados (lo verifica ArchUnit). Bean Validation con listas blancas. Orden por lista blanca. Rechazo de campos desconocidos. Headers validados. Logs sin CRLF. |
| Plataforma | Contenedores non-root con FS de solo lectura, `cap_drop: ALL` y `no-new-privileges`. Red de backend interna. Actuator sin exposición externa. Usuarios de BD de mínimo privilegio. |

Mapeo completo a OWASP Top 10 y OWASP API Security Top 10 en [`docs/seguridad.md`](docs/seguridad.md).

---

## Rendimiento, escalabilidad y resiliencia

- **Concurrencia de saldos:** bloqueo pesimista de la fila de la cuenta (`SELECT … FOR UPDATE` con `lock_timeout`).
  La regla de saldo vive en el dominio y la base tiene `CHECK (saldo >= 0)`.
- **Idempotencia:** `Idempotency-Key` por usuario con huella SHA-256 del cuerpo, guardada en la misma transacción
  que el movimiento. Los reintentos devuelven la respuesta original.
- **Eventos:**
  - Outbox con `FOR UPDATE SKIP LOCKED` (escala con N réplicas), productor idempotente y circuit breaker.
  - El consumidor es idempotente (`evento_procesado`) y tolera eventos fuera de orden por versión.
  - Errores: backoff exponencial y DLT.
- **Pools de conexiones:**
  - HikariCP con tamaño fijo, `statement_timeout`, `lock_timeout` y detección de fugas.
  - cuenta-service separa un pool de **escritura** y otro de **lectura** (`readOnly` → réplica).
  - Regla de dimensionamiento: `réplicas × pool ≤ max_connections − reserva`.
- **Java 21:**
  - Virtual threads, records, `sealed` + pattern matching en el manejo de errores y los eventos.
  - Imágenes con CDS para arrancar más rápido al escalar.
- **Escalado:** HPA por CPU (horizontal) y VPA solo de memoria (vertical). En AWS, Aurora Serverless v2 escala por
  ACU y EKS Auto Mode agrega nodos.
- **Protección:** bulkhead en reportes (503 + `Retry-After`) y rate limit en el borde.

Detalle en [`docs/escalabilidad.md`](docs/escalabilidad.md).

---

## Calidad

- **Gate antes de cada commit** (hook versionado en `.githooks/`):
  - Spotless.
  - Pruebas unitarias con **JaCoCo ≥ 80 %** de líneas y ramas por módulo.
  - **SonarQube** local con el quality gate `Banca-Gate`.
  - **Snyk** sobre dependencias, IaC y contenedores.
  - **Cero hallazgos de severidad media o superior.**
- **CI (GitHub Actions)** replica el gate y suma:
  - CodeQL, Trivy y Gitleaks;
  - E2E con Newman sobre `docker compose`;
  - la verificación de `BaseDatos.sql`.

Detalle en [`docs/calidad.md`](docs/calidad.md).

---

## Despliegue en AWS

Infraestructura como código en [`deploy/terraform`](deploy/terraform) y chart Helm en [`deploy/helm`](deploy/helm):

- EKS Auto Mode, Aurora PostgreSQL Serverless v2, Amazon MSK (TLS + IAM), ECR y Secrets Manager con KMS;
- ALB con TLS;
- HPA y VPA.

**Estado: validado, no desplegado.** En cada push, el job *Infraestructura como codigo* de CI pasa
`terraform validate`, tflint, Trivy, `helm lint` y kubeconform. No se aplicó en una cuenta real para no incurrir en
costos: EKS, MSK y Aurora suman ≈ USD 9–10 por día.

Para levantarlo en una cuenta propia: `apply`, demo y `destroy`. Pasos, costos y destrucción en
[`docs/despliegue-aws.md`](docs/despliegue-aws.md).

---

## Supuestos sobre el enunciado

| # | Ambigüedad | Decisión |
|---|---|---|
| 1 | Los clientes de ejemplo no traen género, edad ni identificación | Se definen valores de prueba (identificaciones ficticias de 10 dígitos). |
| 2 | Columna "Contraseña estado" | Son dos campos: contraseña y estado. |
| 3 | "Persona debe manejar su PK" | Herencia JPA `JOINED`: tabla `persona` con PK propia; `cliente` la hereda por FK. |
| 4 | JSON de ejemplo con claves con espacios y acentos | Claves en camelCase (`numeroCuenta`, `saldoDisponible`), estándar en APIs JSON. |
| 5 | Fecha `10/2/2022` ambigua (d/M o M/d) | ISO-8601 (`2022-02-10`), interpretada en la zona del banco (`America/Guayaquil`). |
| 6 | Los movimientos no traen fecha | La fecha la pone el servidor (no se puede falsear). Los datos históricos del ejemplo están en `BaseDatos.sql`. |
| 7 | CRU de Movimiento vs. inmutabilidad contable | PUT y PATCH solo editan la descripción. Los montos se corrigen con `POST /movimientos/{id}/reverso`. |
| 8 | Solo se menciona "saldo inicial" | `saldoInicial` es inmutable; `saldoDisponible` se actualiza con cada movimiento y cada movimiento guarda el saldo resultante. |
| 9 | Parámetro `cliente` del reporte | Es el `clienteId` (UUID): no enumerable y no expone datos personales en la URL. |
| 10 | Eliminar un cliente con cuentas | Borrado lógico. El evento `ClienteEliminado` inactiva sus cuentas; su historial se conserva. |
| 11 | `fecha=<rango>` | `fecha=inicio,fin` (inclusive), máximo 366 días. También se aceptan `fechaInicio`/`fechaFin`. |
| 12 | Forma del reporte | `formato=anidado` (cliente → cuentas con saldos y totales → movimientos) por defecto; `formato=plano` devuelve las filas del ejemplo. |
| 13 | Saldo insuficiente: 400 o 422 | **422** con `code: SALDO_NO_DISPONIBLE`: la petición es válida, pero viola una regla de negocio. |
| 14 | Postman v9.13.2 | Colección en formato v2.1, con scripts compatibles con v9 y con Newman 6. |
| 15 | URL de ejemplo `http://{servidor}:{puerto}/api/{metodo}` | Se usa **`https://`** por el cifrado en tránsito (puerto 8443 por defecto). La colección arma `{{protocolo}}://{{servidor}}:{{puerto}}/api/...`. Una petición `http://` al gateway recibe 400 (*plain HTTP request sent to HTTPS port*). |

---

## Estructura del repositorio

```
├─ platform/chassis-starter     Microservice chassis: errores RFC 9457, seguridad JWT, JWE, enmascaramiento,
│                               correlación, paginación segura (sin lógica de negocio)
├─ cliente-service/             cliente-domain · cliente-application · cliente-infrastructure · cliente-boot
├─ cuenta-service/              cuenta-domain · cuenta-application · cuenta-infrastructure · cuenta-boot
├─ db/                          BaseDatos.sql (generado) y semilla de los casos de uso
├─ deploy/docker/               Dockerfile, gateway Nginx, Postgres (TLS, usuarios por servicio), cert-init
├─ deploy/helm/  deploy/terraform/   Despliegue en AWS EKS
├─ postman/                     Colección v2.1 y environments (local, aws)
├─ perf/k6/                     Prueba de carga
├─ scripts/                     e2e (Newman), perf (k6), db, dev (admin, JWE), iac (validación), quality (gate),
│                               package.sh (zip del entregable con git archive)
├─ docs/                        Arquitectura, funcional, seguridad, escalabilidad, eventos, calidad, ADRs, OpenAPI
└─ docker-compose.yml
```

---

## Documentación adicional

- [Arquitectura](docs/arquitectura.md): C4, hexagonal y secuencias.
- [Funcional](docs/funcional.md): reglas de negocio, reporte y errores.
- [Eventos](docs/eventos.md): contrato CloudEvents, tópicos y DLT.
- [Seguridad](docs/seguridad.md): OWASP y anti-inyección.
- [Escalabilidad y resiliencia](docs/escalabilidad.md).
- [Calidad](docs/calidad.md).
- [Despliegue en AWS](docs/despliegue-aws.md).
- [Decisiones de arquitectura (ADR)](docs/adr).
- Javadoc: `./mvnw -DskipTests install && ./mvnw javadoc:aggregate` → `target/reports/apidocs/index.html`.
