# Rendimiento, escalabilidad y resiliencia

## Rendimiento

| Medida | Dónde |
|---|---|
| Índices por patrón de acceso | `movimiento(cuenta_id, fecha)` para el reporte y el listado por cuenta; `movimiento(fecha DESC, id DESC)` para el listado general; `cuenta(cliente_id, numero_cuenta)`; índices parciales del outbox (pendientes / publicados) |
| Sin N+1 | El reporte es **una** consulta con `LEFT JOIN` y proyección a `record`. Los listados paginan en la base. |
| Escrituras en lote | Secuencias con `INCREMENT 50` (optimizador *pooled* de Hibernate: una ida a la base cada 50 ids), `jdbc.batch_size=50`, `order_inserts` y `order_updates` |
| Sin sesión abierta en la vista | `spring.jpa.open-in-view=false`: la conexión se libera al terminar la transacción, no al terminar la respuesta |
| Virtual threads (Java 21) | `spring.threads.virtual.enabled=true`: miles de peticiones concurrentes sin agotar hilos de plataforma. El límite real es el pool de conexiones (ver abajo). |
| Arranque rápido | Imagen por capas + **CDS** (`-XX:SharedArchiveFile`), generado con un arranque de entrenamiento en el Dockerfile. Un pod nuevo atiende antes, lo que acelera el escalado horizontal. |
| Lecturas fuera del primario | cuenta-service enruta `@Transactional(readOnly = true)` a un pool de lectura (réplica de Aurora en AWS). Las escrituras y el bloqueo de saldo quedan en el primario. |

### Medición (k6, local)

`scripts/perf/k6.sh` con 40 movimientos/s a través del gateway TLS, 20 cuentas en disputa y el 40 % de retiros
(algunos rechazados por saldo):

| Métrica | Valor |
|---|---|
| Movimientos | 1840 en 60 s (rampa de 20 s, meseta de 30 s a 40/s y bajada de 10 s) |
| Latencia `POST /movimientos` | p50 = 19 ms · p95 = 47 ms · p99 = 117 ms |
| Errores HTTP | 0 % (los 422 por saldo son respuestas esperadas) |
| Integridad | en las 20 cuentas, `saldo final = saldo inicial + Σ movimientos` |

El techo local es el rate limit del gateway (50 r/s por IP), que es intencional. Para medir capacidad en EKS:
`BASE_URL=https://<alb>/api ADMIN_CONTRASENA=... RPS=150 DURACION=5m scripts/perf/k6.sh`, mientras se observa
cómo el HPA agrega réplicas y Karpenter agrega nodos (ver [despliegue en AWS](despliegue-aws.md#5-pruebas)).

## Pools de conexiones (HikariCP)

| Pool | Tamaño | Timeouts |
|---|---|---|
| cliente-service | 10 (fijo: `minimum-idle = maximum-pool-size`) | conexión 3 s · `statement_timeout` 5 s · `lock_timeout` 3 s · `idle_in_transaction` 10 s |
| cuenta-service, escritura | 10 (fijo) | igual |
| cuenta-service, lectura | 6 (fijo) | `statement_timeout` 10 s (reportes) |

- **Pool fijo:** evita crear conexiones durante un pico, que es justo cuando más caro resulta.
- `max-lifetime` es de 25 min, menor que los timeouts de la base y del balanceador. `keepalive-time` es de 2 min y
  `leak-detection-threshold` de 20 s.
- **Dimensionamiento:** `réplicas_max × (pool_escritura + pool_lectura) ≤ max_connections − reserva`. Ejemplo con 6
  réplicas de cuenta-service: 6 × 16 = 96 conexiones. Con más réplicas, el siguiente paso es **RDS Proxy**, que
  multiplexa conexiones, antes que agrandar los pools.
- **Virtual threads + pool:** con hilos virtuales el cuello de botella deja de ser el número de hilos y pasa a ser
  el pool. Por eso cada operación tiene timeouts cortos y los reportes, que son caros, pasan por un **bulkhead**
  (4 concurrentes por réplica, 200 ms de espera, si no 503 + `Retry-After`). Así un pico de reportes no deja sin
  conexiones a los movimientos.
- **Pinning:** Hikari y pgjdbc usan `ReentrantLock`, y el código propio no usa `synchronized` en el camino de E/S.

## Concurrencia sobre el saldo

- `SELECT … FOR UPDATE` sobre la fila de la cuenta, dentro de la transacción del movimiento, con `lock_timeout`
  de 3 s. Si se agota, responde 409 `RECURSO_OCUPADO` con `Retry-After: 1`.
- **Por qué pesimista y no optimista:** en una cuenta con mucha actividad (un comercio), el bloqueo optimista produce
  tormentas de reintentos. El pesimista serializa solo los movimientos de esa cuenta, mantiene la latencia acotada y
  no rechaza operaciones válidas. El bloqueo optimista (`@Version` + `If-Match`) se usa donde el conflicto es raro:
  la edición de clientes y de cuentas.
- La base valida `CHECK (saldo_disponible >= 0)` como segunda línea de defensa.
- **Probado:** 20 retiros concurrentes de 100 sobre 1000 → exactamente 10 aplicados y saldo 0 (`CuentaApiIT`). Bajo
  carga, el teardown de k6 comprueba la integridad de las 20 cuentas.

## Escalado horizontal

| Componente | Cómo escala |
|---|---|
| Servicios | Sin estado: sin sesión, con JWT, y la idempotencia vive en la base. **HPA** por CPU (`autoscaling/v2`, de 2 a 6 réplicas, con estabilización para evitar oscilaciones). PDB y `topologySpreadConstraints` entre zonas. |
| Outbox relay | Corre en todas las réplicas; `FOR UPDATE SKIP LOCKED` reparte los lotes sin un lock distribuido (sin ShedLock ni elección de líder). |
| Consumidor Kafka | Paralelismo máximo = particiones (3). Con más réplicas que particiones sobran consumidores ociosos: se aumentan las particiones (la clave `clienteId` conserva el orden por cliente). |
| Nodos | **EKS Auto Mode** (Karpenter administrado) agrega nodos y elige el tamaño de instancia según los pods pendientes, incluidos Graviton y spot. |

## Escalado vertical

| Componente | Cómo escala |
|---|---|
| Pods | **VPA** solo para memoria, en modo `Recreate`, para no competir con el HPA, que escala por CPU. La JVM usa `MaxRAMPercentage=75`, así que el heap sigue al límite del contenedor. |
| Base de datos | **Aurora Serverless v2**: escala por ACU (de 0.5 a 4 en la demo) sin reiniciar. El lector opcional absorbe los reportes. |
| Kafka | MSK provisionado: se aumentan brokers o el tamaño de instancia. El almacenamiento escala automáticamente. |

## Resiliencia

| Falla | Comportamiento |
|---|---|
| Kafka caído | cliente-service sigue aceptando altas (outbox). El circuit breaker del relay evita martillar al broker. Al volver, los eventos se publican en orden. **Probado:** se detuvo el broker durante una corrida completa de la colección Postman, que pasó sin fallos. |
| Evento duplicado o fuera de orden | Se descarta (`evento_procesado`) o se ignora (versión menor). |
| Evento venenoso | Va a la DLT sin bloquear la partición. |
| Base lenta | `connection-timeout` de 3 s, `statement_timeout` de 5 s y `lock_timeout` de 3 s: la petición falla rápido en lugar de acumular hilos. |
| Reintento del cliente HTTP | `Idempotency-Key`: el reintento recibe la respuesta original, sin un segundo cargo. |
| Pico de reportes | Bulkhead → 503 + `Retry-After`, sin afectar a los movimientos. |
| Abuso desde una IP | Rate limit en el gateway (429) y en el login. |
| Réplica que muere | Probes de readiness y liveness; Kubernetes la saca del balanceo. **Graceful shutdown** de 20 s y `preStop`: las peticiones en curso terminan. |
| cliente-service caído | cuenta-service sigue operando: valida los JWT con la llave pública y conoce a los clientes por la réplica local. |

## Evolución a gran escala

- **Movimientos a millones por día:** particionar `movimiento` por rango de fecha (particionamiento declarativo de
  Postgres) y archivar los períodos cerrados.
- **Reportes:** una proyección CQRS precalculada (saldo diario por cuenta) alimentada por eventos de movimientos.
- **Caché** de lecturas de cuentas (Redis), con invalidación por evento. Hoy no se necesita.
- **Observabilidad:** OpenTelemetry (trazas distribuidas a través de Kafka) con Grafana y Prometheus.
