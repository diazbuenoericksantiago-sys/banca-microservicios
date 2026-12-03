package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.ClienteId;
import java.util.UUID;

/**
 * Evento de cliente recibido de cliente-service (CloudEvent ya interpretado).
 *
 * @param eventoId identificador del evento, para descartar duplicados
 * @param clienteId cliente
 * @param nombre nombre del cliente
 * @param estado estado del cliente
 * @param eliminado si el cliente fue eliminado
 * @param version version del cliente en el origen
 */
public record EventoCliente(
        UUID eventoId, ClienteId clienteId, String nombre, boolean estado, boolean eliminado, long version) {}
