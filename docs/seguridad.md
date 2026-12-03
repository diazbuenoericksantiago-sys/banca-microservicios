# Seguridad

## Modelo

```mermaid
flowchart LR
    U[Usuario] -- "TLS 1.2/1.3" --> G[Gateway<br/>rate limit · 64 KB · HSTS]
    G -- red interna --> S[Servicios<br/>JWT RS256 · roles · propiedad]
    S -- "TLS verify-full<br/>usuario DML" --> P[(Postgres)]
    S -- "TLS (SSL bundle)" --> K{{Kafka}}
```

- **Zonas:** solo el gateway publica un puerto. Postgres, Kafka y los servicios viven en una red Docker `internal`
  sin salida. En AWS se replica con subredes privadas, security groups y un ALB público.
- **Identidad:** cliente-service emite JWT RS256 de 15 minutos con `sub = clienteId` (o el id del operador),
  `roles`, `iss` y `aud`. Ambos servicios validan con la llave pública, con el algoritmo fijado a RS256.
- **Secretos:** ninguno en el repositorio ni en las imágenes.
  - En local los genera `cert-init` en un volumen y cada contenedor monta solo su subcarpeta. Spring los lee como
    archivos (`configtree`), no como variables de entorno visibles en `docker inspect`.
  - En AWS viven en Secrets Manager con KMS y se sincronizan con External Secrets.

## OWASP API Security Top 10 (2023)

| Riesgo | Control |
|---|---|
| **API1 Broken Object Level Authorization (IDOR)** | La propiedad se comprueba en la capa de aplicación (`Autorizacion`, `UsuarioActualPort`), no en el controlador: ningún adaptador nuevo puede saltársela. Los identificadores públicos son UUID no enumerables (`clienteId`, `movimientoId`). Un recurso ajeno responde **404**, sin distinguirlo de uno inexistente. Lo prueban `CuentaApiIT`, Karate y Postman: cuenta, cliente, reporte y movimiento ajenos. |
| API2 Broken Authentication | bcrypt (`DelegatingPasswordEncoder`, permite migrar de algoritmo). Bloqueo de 15 min tras 5 intentos fallidos (regla de dominio). Rate limit de login en el gateway (5 r/s) y en el servicio (Resilience4j). Tokens cortos, con `iss`, `aud` y `exp` validados. La contraseña del operador debe tener al menos 12 caracteres. |
| API3 Broken Object Property Level Authorization | DTO de entrada y salida separados de las entidades. `FAIL_ON_UNKNOWN_PROPERTIES` rechaza campos extra (asignación masiva → 400). La contraseña es solo de escritura. Un cliente solo puede modificar dirección, teléfono y contraseña. `saldoInicial` y `saldoDisponible` no se pueden asignar. |
| API4 Unrestricted Resource Consumption | Gateway: 50 r/s por IP con ráfaga de 100, 50 conexiones por IP, cuerpo de 64 KB y timeouts. Servicio: filtro de tamaño de cuerpo, páginas de máximo 100, rango de reporte de máximo 366 días, bulkhead en reportes, `statement_timeout` y `lock_timeout`. |
| API5 Broken Function Level Authorization | `@PreAuthorize` con expresiones estáticas por endpoint (ADMIN para crear, eliminar, revertir y abrir cuentas). Probado: un CLIENTE que intenta abrir una cuenta recibe 403. |
| API6 Unrestricted Access to Sensitive Business Flows | `Idempotency-Key` obligatorio en movimientos: un reintento o doble clic no duplica un retiro. Bloqueo pesimista contra la carrera de saldo. |
| API7 SSRF | Los servicios no hacen peticiones a URLs recibidas. La llave del cliente para JWE llega como JWK en un header, no como URL. |
| API8 Security Misconfiguration | Cabeceras `HSTS`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer` y CSP restrictiva. Actuator expone solo `health`, `info` y `prometheus`, y el gateway no los publica. Los errores no muestran trazas. Swagger se desactiva con `API_DOCS_ENABLED=false`. Sin sesiones (`STATELESS`). |
| API9 Improper Inventory Management | Versión en el contrato (`v1`) y en los tópicos (`clientes.v1.eventos`). Contratos OpenAPI exportados en `docs/openapi/`. |
| API10 Unsafe Consumption of APIs | Los eventos consumidos se validan: tipo conocido, campos obligatorios y UUID válidos. Los inválidos van a la DLT y nunca se aplican a medias. |

## OWASP Top 10 (2021)

| Riesgo | Control |
|---|---|
| A01 Broken Access Control | Ver API1 y API5. |
| A02 Cryptographic Failures | TLS en todos los saltos: Postgres `sslmode=verify-full` con `hostnossl reject` en `pg_hba.conf`, y Kafka SSL. Contraseñas con bcrypt. JWE opcional del payload. Cifrado en reposo con KMS en AWS (Aurora, MSK, EBS, secretos). |
| A03 Injection | Ver la sección siguiente. |
| A04 Insecure Design | Reglas de negocio en el dominio. Restricciones `CHECK` en la base como segunda línea. Inmutabilidad contable (reverso en lugar de edición). Idempotencia. |
| A05 Security Misconfiguration | Contenedores non-root (uid 10001) con FS de solo lectura, `cap_drop: ALL` y `no-new-privileges`. Red interna. Imagen JRE sobre Alpine, parchada al construir y fijada por digest. |
| A06 Vulnerable Components | Gate con Snyk (dependencias, contenedores, IaC) y SonarQube: cero hallazgos de severidad media o superior. En CI, Trivy, CodeQL y Dependabot. Las correcciones de versiones están en [calidad](calidad.md#componentes-vulnerables-corregidos). |
| A07 Identification and Authentication Failures | Ver API2. |
| A08 Software and Data Integrity Failures | Jackson sin *default typing* polimórfico. Sin serialización Java. Imágenes construidas desde el código en CI y con tags inmutables en ECR. |
| A09 Security Logging and Monitoring Failures | Logs JSON estructurados con `correlationId` (propagado desde el gateway y devuelto en cada error) y datos sensibles enmascarados. Métricas HTTP por endpoint y estado en `/actuator/prometheus` (los picos de 401/403/429 son alertables). Los bloqueos por intentos fallidos quedan en la base (`intentos_fallidos`, `bloqueado_hasta`). |
| A10 SSRF | Ver API7. |

## Anti-inyección (A03)

| Vector | Control | Prueba |
|---|---|---|
| SQL / JPQL | Solo Spring Data, JPQL con parámetros y Criteria API. ArchUnit prohíbe depender de `EntityManager` y `java.sql.Statement`: no hay dónde armar una consulta con texto. El orden (`sort`) usa una **lista blanca** de propiedades. Usuario de base solo DML: el DDL lo hace Flyway con otro usuario. | `' OR '1'='1` en el número de cuenta (cuerpo y ruta) y `sort=valor;DROP TABLE` → 400/404; la tabla queda intacta |
| Entrada | Bean Validation con **listas blancas** (`@Pattern` para nombre, identificación, teléfono, dirección, número de cuenta y UUID) más invariantes en los value objects del dominio. Tipos estrictos (`BigDecimal` con 2 decimales). | Payloads parametrizados en `CuentaApiIT` y Karate |
| Asignación masiva | `FAIL_ON_UNKNOWN_PROPERTIES` | `saldoDisponible` en el alta de una cuenta → 400 `SOLICITUD_INVALIDA` |
| Log injection | Logs JSON (los saltos de línea se escapan) y sanitización CRLF de valores de usuario (`LogSanitizer`) | `LogSanitizerTest` |
| Header / response splitting | `Idempotency-Key` y `X-Correlation-Id` se validan como UUID; nunca se refleja entrada cruda en cabeceras | `Idempotency-Key` inválida → 400 |
| XSS | API solo JSON con `nosniff` y CSP. Los mensajes de error son fijos y no reflejan la entrada. | — |
| Deserialización | Sin *default typing*, sin serialización Java. JWT y JWE con algoritmos fijos (sin `alg: none` ni confusión de algoritmos). | `JwtSupportTest`, `JweServiceTest` |
| SpEL / expresiones | `@PreAuthorize` solo con expresiones estáticas. | — |
| Path traversal | El firewall de Spring Security rechaza separadores codificados (`%2e%2e%2f`). | `MovimientoControllerTest` |

## Datos sensibles

| Dato | En reposo | En respuesta | En logs | En eventos |
|---|---|---|---|---|
| Contraseña | bcrypt | nunca | `****` | nunca |
| Identificación | texto (única, con índice) | `******0001` | enmascarada | no viaja |
| Teléfono | texto | `******785` | enmascarado | no viaja |
| Token JWT | — | solo en el login | `****` (patrón `eyJ…`) | — |

El enmascaramiento tiene tres capas independientes:

1. `toString()` de los value objects.
2. El serializador `@Sensible` en los DTO.
3. `MaskingJsonGeneratorDecorator` en el encoder de logs, por nombre de campo y por patrón.

Un descuido en una capa no expone el dato.

## Cifrado de payloads (JWE, opcional)

Además de TLS, un cliente puede cifrar el cuerpo de extremo a extremo hasta el servicio, de modo que el gateway y
los proxies intermedios no lo ven en claro:

- **Petición:** `Content-Type: application/jose` con un JWE compacto (`RSA-OAEP-256` + `A256GCM`) cifrado con la
  llave pública que publica `GET /api/seguridad/jwks` (`use: enc`).
- **Respuesta:** `Accept: application/jose` + `X-Client-Jwk: <JWK pública del cliente>`. La respuesta llega
  cifrada para ese cliente.

Se activa con `JWE_ENABLED=true`; sin esos headers, la API sigue funcionando en claro sobre TLS. Demostración sin
dependencias: [`scripts/dev/jwe-demo.mjs`](../scripts/dev/jwe-demo.mjs).

## Excepciones documentadas del código

El gate exige cero hallazgos de severidad media o superior en SonarQube. Esta es la única supresión en el código
Java, revisada y explícita en el lugar donde aplica:

| Hallazgo | Decisión |
|---|---|
| Sonar `java:S4502`: CSRF desactivado en el chassis (`ChassisSecurityAutoConfiguration`) | CSRF explota credenciales que el navegador adjunta solo (cookies o autenticación básica). Esta API es *stateless* (`SessionCreationPolicy.STATELESS`), no emite cookies y autentica únicamente con `Authorization: Bearer`, que un sitio ajeno no puede adjuntar. Se suprime con `@SuppressWarnings("java:S4502")` y la justificación junto a la anotación. Si algún día se autentica con cookies, CSRF debe volver a activarse. |

Las excepciones de la infraestructura están en [despliegue en AWS](despliegue-aws.md#excepciones-documentadas).

## Fuera de alcance (evolución para producción)

- Proveedor de identidad externo (OIDC: Cognito o Keycloak) con MFA, refresh tokens y revocación.
- Rotación automática de llaves JWT y JWE con `kid` múltiples en el JWKS (el formato ya lo soporta).
- mTLS entre servicios (service mesh). Hacia MSK los pods ya se autentican con IAM (Pod Identity), sin usuarios ni
  contraseñas de Kafka.
- WAF siempre activo. Hoy es opcional (`enable_waf = true`): reglas administradas de AWS (OWASP, SQLi, entradas
  maliciosas, reputación de IP) y límite por IP delante del ALB.
