package com.banca.cliente.application.command;

import com.banca.cliente.domain.model.Genero;
import com.banca.cliente.domain.model.Telefono;

/**
 * Cambios solicitados sobre un cliente. Para un reemplazo completo (PUT) llegan todos los datos obligatorios;
 * para uno parcial (PATCH), solo los que cambian. Los {@code null} significan "sin cambio".
 *
 * @param nombre nombre
 * @param genero genero
 * @param edad edad
 * @param direccion direccion
 * @param telefono telefono
 * @param estado estado
 * @param contrasena contrasena nueva en claro
 */
public record ActualizarClienteCommand(
        String nombre,
        Genero genero,
        Integer edad,
        String direccion,
        Telefono telefono,
        Boolean estado,
        String contrasena) {

    @Override
    public String toString() {
        return "ActualizarClienteCommand[contrasena=" + (contrasena == null ? "sin cambio" : "****") + "]";
    }
}
