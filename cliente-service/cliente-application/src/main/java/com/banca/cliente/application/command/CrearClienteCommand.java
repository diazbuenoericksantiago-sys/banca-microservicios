package com.banca.cliente.application.command;

import com.banca.cliente.domain.model.DatosPersona;

/**
 * Datos para registrar un cliente.
 *
 * @param persona datos personales validados
 * @param contrasena contrasena en claro (se transforma en hash de inmediato)
 * @param estado estado inicial
 */
public record CrearClienteCommand(DatosPersona persona, String contrasena, boolean estado) {

    @Override
    public String toString() {
        return "CrearClienteCommand[identificacion=" + persona.identificacion() + ", contrasena=****, estado=" + estado
                + "]";
    }
}
