# 0013. Pools de escritura y lectura, virtual threads y bulkhead

Estado: aceptada

## Contexto

Los reportes son consultas largas; los movimientos son cortos y frecuentes. Con virtual threads, el límite real de concurrencia es el pool de conexiones.

## Decisión

cuenta-service tiene dos pools Hikari fijos: escritura (primario) y lectura (`readOnly`, réplica en Aurora), enrutados con `LazyConnectionDataSourceProxy`. Cada uno tiene su `statement_timeout`. Los reportes pasan por un bulkhead de Resilience4j (4 concurrentes por réplica); si se llena, responden 503 + `Retry-After`.

## Alternativas consideradas

Un solo pool más grande (un pico de reportes deja sin conexiones a los movimientos). Limitar con hilos de plataforma (desperdicia el beneficio de los virtual threads).

## Consecuencias

Se debe respetar `réplicas × (pool_escritura + pool_lectura) ≤ max_connections − reserva`. Con más réplicas, el siguiente paso es RDS Proxy.
