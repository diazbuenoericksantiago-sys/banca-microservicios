package com.banca.cuenta.infrastructure.adapter.in.messaging;

import com.banca.cuenta.application.model.EventoCliente;
import com.banca.cuenta.application.port.in.SincronizarClienteUseCase;
import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.model.ClienteId;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consume los eventos de clientes (CloudEvents en JSON estructurado) y actualiza la replica local.
 *
 * <ul>
 *   <li>Lector tolerante: un tipo desconocido (por ejemplo, una version futura) se ignora.
 *   <li>Un evento mal formado lanza {@link EventoInvalidoException}, que el manejador de errores envia a la DLT sin
 *       reintentos. Los errores transitorios (base de datos caida) se reintentan con backoff exponencial.
 * </ul>
 */
@Component
public class ClienteEventosListener {

    /** Tipos de evento soportados. */
    static final Set<String> TIPOS =
            Set.of("com.banca.cliente.creado.v1", "com.banca.cliente.actualizado.v1", "com.banca.cliente.eliminado.v1");

    private static final Logger LOG = LoggerFactory.getLogger(ClienteEventosListener.class);

    private final SincronizarClienteUseCase sincronizar;
    private final JsonMapper json;

    /**
     * Crea el consumidor.
     *
     * @param sincronizar caso de uso de sincronizacion
     * @param json mapper JSON
     */
    public ClienteEventosListener(SincronizarClienteUseCase sincronizar, JsonMapper json) {
        this.sincronizar = sincronizar;
        this.json = json;
    }

    /**
     * Procesa un evento.
     *
     * @param registro registro de Kafka (llave = clienteId, valor = CloudEvent)
     */
    @KafkaListener(
            id = "cuenta-clientes",
            topics = "${banca.cuenta.eventos.topico-clientes:clientes.v1.eventos}",
            groupId = "${spring.kafka.consumer.group-id:cuenta-service}")
    public void recibir(ConsumerRecord<String, String> registro) {
        Optional<EventoCliente> evento = interpretar(registro.value());
        if (evento.isEmpty()) {
            LOG.warn(
                    "Evento de tipo no soportado ignorado (particion {}, offset {})",
                    registro.partition(),
                    registro.offset());
            return;
        }
        boolean aplicado = sincronizar.aplicar(evento.get());
        LOG.info(
                "Evento {} de cliente {} {}",
                evento.get().eventoId(),
                evento.get().clienteId(),
                aplicado ? "aplicado" : "duplicado, ignorado");
    }

    /**
     * Interpreta el CloudEvent.
     *
     * @param payload JSON del evento
     * @return evento, o vacio si el tipo no es soportado
     */
    Optional<EventoCliente> interpretar(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new EventoInvalidoException("Evento vacio");
        }
        try {
            JsonNode raiz = json.readTree(payload);
            if (!"1.0".equals(texto(raiz, "specversion"))) {
                throw new EventoInvalidoException("specversion no soportada");
            }
            if (!TIPOS.contains(texto(raiz, "type"))) {
                return Optional.empty();
            }
            JsonNode datos = requerido(raiz, "data");
            return Optional.of(new EventoCliente(
                    UUID.fromString(texto(raiz, "id")),
                    ClienteId.de(texto(datos, "clienteId")),
                    texto(datos, "nombre"),
                    requerido(datos, "estado").asBoolean(),
                    requerido(datos, "eliminado").asBoolean(),
                    requerido(datos, "version").asLong()));
        } catch (JacksonException | IllegalArgumentException | DatoInvalidoException e) {
            throw new EventoInvalidoException(
                    "Evento mal formado: " + e.getClass().getSimpleName());
        }
    }

    private static JsonNode requerido(JsonNode nodo, String campo) {
        JsonNode valor = nodo.get(campo);
        if (valor == null || valor.isNull()) {
            throw new EventoInvalidoException("Falta el campo " + campo);
        }
        return valor;
    }

    private static String texto(JsonNode nodo, String campo) {
        JsonNode valor = requerido(nodo, campo);
        if (!valor.isString()) {
            throw new EventoInvalidoException("El campo " + campo + " debe ser texto");
        }
        return valor.asString();
    }
}
