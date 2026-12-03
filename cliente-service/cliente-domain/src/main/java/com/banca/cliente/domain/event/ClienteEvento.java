package com.banca.cliente.domain.event;

import com.banca.cliente.domain.model.ClienteId;
import java.time.Instant;
import java.util.UUID;

/**
 * Evento de dominio del cliente, publicado de forma asincrona para el servicio de cuentas.
 *
 * <p>Solo contiene los datos que necesita el consumidor (minimizacion de datos): ni identificacion, ni telefono,
 * ni direccion. La {@code version} permite descartar eventos que lleguen fuera de orden.
 */
public sealed interface ClienteEvento permits ClienteCreado, ClienteActualizado, ClienteEliminado {

    /**
     * Identificador unico del evento, usado por el consumidor para la idempotencia.
     *
     * @return UUID del evento
     */
    UUID eventoId();

    /**
     * Cliente afectado.
     *
     * @return identificador publico del cliente
     */
    ClienteId clienteId();

    /**
     * Nombre del cliente (necesario para el reporte de estado de cuenta).
     *
     * @return nombre
     */
    String nombre();

    /**
     * Estado del cliente despues del cambio.
     *
     * @return {@code true} si esta activo
     */
    boolean estado();

    /**
     * Version del cliente que refleja este evento.
     *
     * @return version
     */
    long version();

    /**
     * Instante en que ocurrio.
     *
     * @return instante
     */
    Instant ocurridoEn();
}
