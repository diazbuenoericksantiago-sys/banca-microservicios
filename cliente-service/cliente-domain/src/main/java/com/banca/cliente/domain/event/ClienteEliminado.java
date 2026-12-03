package com.banca.cliente.domain.event;

import com.banca.cliente.domain.model.ClienteId;
import java.time.Instant;
import java.util.UUID;

/**
 * Se elimino (logicamente) un cliente. El servicio de cuentas inactiva sus cuentas al recibirlo.
 *
 * @param eventoId identificador del evento
 * @param clienteId cliente eliminado
 * @param nombre nombre
 * @param estado siempre {@code false}
 * @param version version del cliente
 * @param ocurridoEn instante
 */
public record ClienteEliminado(
        UUID eventoId, ClienteId clienteId, String nombre, boolean estado, long version, Instant ocurridoEn)
        implements ClienteEvento {}
