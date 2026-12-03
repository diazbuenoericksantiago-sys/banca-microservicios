package com.banca.cliente.domain.event;

import com.banca.cliente.domain.model.ClienteId;
import java.time.Instant;
import java.util.UUID;

/**
 * Se registro un cliente nuevo.
 *
 * @param eventoId identificador del evento
 * @param clienteId cliente creado
 * @param nombre nombre
 * @param estado estado inicial
 * @param version version del cliente
 * @param ocurridoEn instante
 */
public record ClienteCreado(
        UUID eventoId, ClienteId clienteId, String nombre, boolean estado, long version, Instant ocurridoEn)
        implements ClienteEvento {}
