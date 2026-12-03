# 0007. Idempotency-Key obligatorio en movimientos

Estado: aceptada

## Contexto

Un timeout de red o un doble clic pueden reenviar un retiro. En banca eso es un doble cargo.

## Decisión

`POST /movimientos` exige el header `Idempotency-Key` (UUID). Se guarda por usuario (`sujeto`, `clave`) con la huella SHA-256 del cuerpo, en la misma transacción que el movimiento. Una repetición devuelve la respuesta original con `Idempotent-Replayed: true`; la misma clave con otro cuerpo responde 422. Las claves se purgan a las 24 h.

## Alternativas consideradas

Deduplicar por contenido (dos retiros legítimos iguales serían rechazados). Redis (otra pieza de infraestructura, y sin atomicidad con el movimiento).

## Consecuencias

El cliente debe generar la clave. A cambio, los reintentos son seguros en toda la cadena: Postman, k6 y el futuro front.
