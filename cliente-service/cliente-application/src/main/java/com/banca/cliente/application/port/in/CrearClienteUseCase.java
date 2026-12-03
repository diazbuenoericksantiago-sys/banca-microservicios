package com.banca.cliente.application.port.in;

import com.banca.cliente.application.command.CrearClienteCommand;
import com.banca.cliente.application.model.ClienteResultado;

/** Registrar un cliente (solo operadores). */
public interface CrearClienteUseCase {

    /**
     * Registra un cliente y publica el evento {@code ClienteCreado}.
     *
     * @param comando datos del cliente
     * @return cliente registrado
     */
    ClienteResultado crear(CrearClienteCommand comando);
}
