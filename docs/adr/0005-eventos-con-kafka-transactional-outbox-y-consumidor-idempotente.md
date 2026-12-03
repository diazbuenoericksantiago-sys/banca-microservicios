# 0005. Eventos con Kafka, Transactional Outbox y consumidor idempotente

Estado: aceptada

## Contexto

El enunciado exige comunicación asíncrona. cuenta-service necesita saber si un cliente existe y está activo, y su nombre para el reporte.

## Decisión

cliente-service escribe los eventos en `outbox_evento` en la misma transacción que el cambio. Un relay los publica en Kafka (`clientes.v1.eventos`, clave `clienteId`, formato CloudEvents) con `FOR UPDATE SKIP LOCKED`. cuenta-service mantiene `cliente_snapshot`, deduplica con `evento_procesado`, ignora versiones viejas y envía los mensajes inválidos a una DLT. Kafka corre en KRaft en local y en Amazon MSK en AWS.

## Alternativas consideradas

Llamada REST síncrona (acopla disponibilidad y contradice el enunciado). RabbitMQ (válido, pero sin replay ni particionado por clave). Publicar en Kafka directamente desde la transacción (doble escritura: se pierden eventos si falla uno de los dos).

## Consecuencias

Consistencia eventual: abrir una cuenta justo después de crear el cliente puede dar 422 `CLIENTE_NO_DISPONIBLE` durante milisegundos. Con Kafka caído no se pierde nada.
