# 0008. Movimientos inmutables: edición de metadatos y reverso

Estado: aceptada

## Contexto

El enunciado pide CRU de Movimiento, pero en contabilidad un movimiento registrado no se edita: alteraría los saldos posteriores y la auditoría.

## Decisión

PUT y PATCH de un movimiento solo cambian la descripción. Un error de monto se corrige con `POST /movimientos/{id}/reverso`, que crea el movimiento opuesto. Hay un único reverso por movimiento, garantizado por una restricción `UNIQUE` en la base.

## Alternativas consideradas

Permitir editar el valor y recalcular los saldos posteriores (rompe el saldo guardado en cada movimiento y la trazabilidad).

## Consecuencias

Se cumple el CRU sin sacrificar la integridad contable. El historial muestra el error y su corrección.
