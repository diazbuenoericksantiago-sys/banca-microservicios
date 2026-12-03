package com.banca.cliente.infrastructure.adapter.out.messaging;

import com.banca.cliente.domain.event.ClienteActualizado;
import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.event.ClienteEliminado;
import com.banca.cliente.domain.event.ClienteEvento;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Serializa los eventos de dominio como CloudEvents 1.0 (modo estructurado, JSON).
 *
 * <p>Contrato publicado en {@code docs/eventos.md}. El {@code data} solo lleva lo que necesita el servicio de
 * cuentas: sin identificacion, telefono ni direccion.
 */
@Component
public class CloudEventMapper {

    /** Origen de los eventos. */
    public static final String SOURCE = "/banca/cliente-service";
    /** Tipo para un cliente creado. */
    public static final String TIPO_CREADO = "com.banca.cliente.creado.v1";
    /** Tipo para un cliente actualizado. */
    public static final String TIPO_ACTUALIZADO = "com.banca.cliente.actualizado.v1";
    /** Tipo para un cliente eliminado. */
    public static final String TIPO_ELIMINADO = "com.banca.cliente.eliminado.v1";

    private final JsonMapper jsonMapper;

    /**
     * Crea el mapper.
     *
     * @param jsonMapper serializador JSON de la aplicacion
     */
    public CloudEventMapper(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * Convierte un evento en una fila del outbox.
     *
     * @param evento evento de dominio
     * @return fila pendiente de publicar
     */
    public OutboxEventoEntity aOutbox(ClienteEvento evento) {
        String tipo = tipo(evento);
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("clienteId", evento.clienteId().toString());
        datos.put("nombre", evento.nombre());
        datos.put("estado", evento.estado());
        datos.put("eliminado", evento instanceof ClienteEliminado);
        datos.put("version", evento.version());

        Map<String, Object> cloudEvent = new LinkedHashMap<>();
        cloudEvent.put("specversion", "1.0");
        cloudEvent.put("id", evento.eventoId().toString());
        cloudEvent.put("type", tipo);
        cloudEvent.put("source", SOURCE);
        cloudEvent.put("subject", evento.clienteId().toString());
        cloudEvent.put("time", evento.ocurridoEn().toString());
        cloudEvent.put("datacontenttype", "application/json");
        cloudEvent.put("data", datos);

        return new OutboxEventoEntity(
                evento.eventoId(),
                evento.clienteId().valor(),
                tipo,
                jsonMapper.writeValueAsString(cloudEvent),
                evento.ocurridoEn());
    }

    /**
     * Tipo CloudEvents versionado de cada evento. El {@code switch} sobre la jerarquia sellada es exhaustivo.
     *
     * @param evento evento de dominio
     * @return tipo
     */
    static String tipo(ClienteEvento evento) {
        return switch (evento) {
            case ClienteCreado creado -> TIPO_CREADO;
            case ClienteActualizado actualizado -> TIPO_ACTUALIZADO;
            case ClienteEliminado eliminado -> TIPO_ELIMINADO;
        };
    }
}
