package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.model.EventoCliente;

/** Aplica los eventos de cliente-service sobre la replica local. */
public interface SincronizarClienteUseCase {

    /**
     * Aplica el evento de forma idempotente.
     *
     * @param evento evento recibido
     * @return {@code false} si el evento ya se habia procesado
     */
    boolean aplicar(EventoCliente evento);
}
