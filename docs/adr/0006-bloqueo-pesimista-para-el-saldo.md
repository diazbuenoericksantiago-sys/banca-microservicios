# 0006. Bloqueo pesimista para el saldo

Estado: aceptada

## Contexto

Dos retiros simultáneos sobre la misma cuenta no pueden dejar el saldo negativo ni perder una actualización.

## Decisión

`SELECT … FOR UPDATE` sobre la fila de la cuenta dentro de la transacción del movimiento, con `lock_timeout` de 3 s (si se agota: 409 `RECURSO_OCUPADO` + `Retry-After`). La regla de saldo vive en `Cuenta` y la base tiene `CHECK (saldo_disponible >= 0)`.

## Alternativas consideradas

Bloqueo optimista con `@Version` y reintento (en cuentas con mucha actividad provoca tormentas de reintentos y rechazos). `SERIALIZABLE` (más abortos y más difícil de razonar).

## Consecuencias

Los movimientos de una misma cuenta se serializan; los de cuentas distintas no compiten. Probado con 20 retiros concurrentes: exactamente 10 aplicados. El bloqueo optimista sigue usándose donde el conflicto es raro: la edición de clientes y cuentas con `If-Match`.
