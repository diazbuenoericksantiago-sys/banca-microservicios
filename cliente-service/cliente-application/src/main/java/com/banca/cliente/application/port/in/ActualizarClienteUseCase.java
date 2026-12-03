package com.banca.cliente.application.port.in;

import com.banca.cliente.application.command.ActualizarClienteCommand;
import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.domain.model.ClienteId;

/** Modificar un cliente. */
public interface ActualizarClienteUseCase {

    /**
     * Aplica los cambios. Un cliente solo puede modificar su direccion, telefono y contrasena; los operadores,
     * cualquier dato salvo la identificacion.
     *
     * @param clienteId cliente a modificar
     * @param comando cambios
     * @param versionEsperada version leida por el solicitante ({@code If-Match}), o {@code null}
     * @return cliente modificado
     */
    ClienteResultado actualizar(ClienteId clienteId, ActualizarClienteCommand comando, Long versionEsperada);
}
