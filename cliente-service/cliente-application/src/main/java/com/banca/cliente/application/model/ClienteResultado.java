package com.banca.cliente.application.model;

import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.DatosPersona;

/**
 * Vista de lectura de un cliente. Nunca incluye la contrasena ni su hash.
 *
 * @param clienteId identificador publico
 * @param persona datos personales
 * @param estado {@code true} si esta activo
 * @param version version para {@code ETag}
 */
public record ClienteResultado(ClienteId clienteId, DatosPersona persona, boolean estado, long version) {

    /**
     * Crea la vista desde el agregado.
     *
     * @param cliente cliente
     * @return vista de lectura
     */
    public static ClienteResultado de(Cliente cliente) {
        return new ClienteResultado(
                cliente.getClienteId(),
                cliente.datosPersona(),
                cliente.isEstado(),
                cliente.getAuditoria().version());
    }
}
