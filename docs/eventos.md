# Contrato de eventos

## Tópicos

| Tópico | Productor | Consumidor | Clave | Particiones | Retención |
|---|---|---|---|---|---|
| `clientes.v1.eventos` | cliente-service (outbox relay) | cuenta-service (grupo `cuenta-service`) | `clienteId` | 3 | 7 días (por defecto del broker) |
| `clientes.v1.eventos.DLT` | cuenta-service (manejador de errores) | operación / reproceso manual | la original | 3 (igual que el original) | 7 días |

- El broker tiene la creación automática de tópicos desactivada: los crea cada servicio al arrancar (`NewTopic`),
  con particiones y réplicas configurables (`KAFKA_REPLICAS`: 1 en local, 3 en MSK).
- La clave `clienteId` envía todos los eventos de un cliente a la misma partición, lo que conserva su orden.
- La versión mayor va en el nombre del tópico (`v1`). Un cambio incompatible crea `clientes.v2.eventos` y conserva
  `v1` mientras existan consumidores.

## Sobre: CloudEvents 1.0 (modo estructurado, JSON)

```json
{
  "specversion": "1.0",
  "id": "5b0f6d3e-6c1d-4a59-8d1e-0b8f0c2f7a11",
  "type": "com.banca.cliente.creado.v1",
  "source": "/banca/cliente-service",
  "subject": "22222222-2222-4222-8222-222222222222",
  "time": "2026-12-03T06:47:40.123Z",
  "datacontenttype": "application/json",
  "data": {
    "clienteId": "22222222-2222-4222-8222-222222222222",
    "nombre": "Marianela Montalvo",
    "estado": true,
    "eliminado": false,
    "version": 0
  }
}
```

| `type` | Cuándo |
|---|---|
| `com.banca.cliente.creado.v1` | Alta de un cliente |
| `com.banca.cliente.actualizado.v1` | Cualquier cambio de datos o de estado |
| `com.banca.cliente.eliminado.v1` | Borrado lógico (`eliminado: true`) |

| Campo de `data` | Uso en cuenta-service |
|---|---|
| `clienteId` | Clave de la réplica `cliente_snapshot` |
| `nombre` | Encabezado del reporte de estado de cuenta |
| `estado`, `eliminado` | Si el cliente puede abrir cuentas. `eliminado: true` inactiva todas sus cuentas. |
| `version` | Versión del agregado (`@Version`): solo se aplica un evento con versión mayor a la guardada |

**Minimización de datos:** el evento no lleva identificación, teléfono, dirección ni contraseña. cuenta-service no
los necesita, y así no se replican datos personales al broker ni a otra base.

## Garantías

| Garantía | Cómo |
|---|---|
| Ningún cambio se queda sin evento | **Transactional Outbox**: el evento se inserta en `outbox_evento` en la misma transacción que el cambio. Si el commit falla, no hay evento; si Kafka está caído, el evento espera. |
| Publicación con N réplicas sin duplicar trabajo | El relay toma lotes con `SELECT … FOR UPDATE SKIP LOCKED`, sin locks distribuidos. |
| Sin pérdidas en el broker | Productor con `acks=all` y `enable.idempotence=true`. El consumidor usa `isolation.level=read_committed`. |
| Sin efectos duplicados | **Consumidor idempotente**: `evento_procesado(evento_id)` se inserta en la misma transacción que el cambio del snapshot. Un reintento del mismo evento se descarta. |
| Tolerancia a desorden | El snapshot se actualiza solo si `version` es mayor a la guardada. |
| Errores transitorios | `DefaultErrorHandler` con backoff exponencial; agotados los reintentos, el mensaje va a la DLT. |
| Mensajes inválidos | Un JSON mal formado o un tipo desconocido no se reintenta: va directo a la DLT con las cabeceras `kafka_dlt-exception-fqcn`, `kafka_dlt-exception-message` y `kafka_dlt-original-*`. |
| Kafka inestable | Circuit breaker de Resilience4j en el relay: con el broker caído no se insiste en cada ciclo. |
| Limpieza | Los eventos publicados se purgan del outbox cada noche. `evento_procesado` se purga a los 7 días, igual que la retención del tópico: un duplicado no puede llegar después de que el original expiró. |

En conjunto, la entrega es *al menos una vez* y el procesamiento *efectivamente una vez*.

## Consistencia eventual: qué ve el usuario

Entre el `201` del alta de un cliente y la llegada del evento a cuenta-service pasan milisegundos en condiciones
normales. Si en ese intervalo se intenta abrir una cuenta para ese cliente, la respuesta es
`422 CLIENTE_NO_DISPONIBLE`: es un error explícito, nunca un dato incorrecto, y se puede reintentar. Si Kafka está
caído, el intervalo dura lo que dure la caída. Mientras tanto, cliente-service sigue aceptando altas y cuenta-service
sigue operando con los clientes que ya conoce.

## Reproceso de la DLT

```bash
# Ver los mensajes en la DLT (local)
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9093 \
  --consumer.config /etc/kafka/secrets/cliente-ssl.properties \
  --topic clientes.v1.eventos.DLT --from-beginning --property print.headers=true
```

Una vez corregida la causa, los mensajes se pueden volver a publicar en `clientes.v1.eventos`. El consumidor es
idempotente, así que reinyectar un evento ya aplicado no tiene efecto.
