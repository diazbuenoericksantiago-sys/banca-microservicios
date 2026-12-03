package com.banca.cliente.domain.event;

import com.banca.cliente.domain.model.ClienteId;
import java.time.Instant;
import java.util.UUID;

/**
 * Se modificaron los datos o el estado de un cliente.
 *
 * @param eventoId identificador del evento
 * @param clienteId cliente modificado
 * @param nombre nombre vigente
 * @param estado estado vigente
 * @param version version del cliente
 * @param ocurridoEn instante
 */
public record ClienteActualizado(
        UUID eventoId, ClienteId clienteId, String nombre, boolean estado, long version, Instant ocurridoEn)
        implements ClienteEvento {}
