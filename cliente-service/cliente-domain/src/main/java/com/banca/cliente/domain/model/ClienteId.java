package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import java.util.Objects;
import java.util.UUID;

/**
 * Identificador publico y opaco del cliente.
 *
 * <p>Es un UUID aleatorio, no enumerable; la llave primaria numerica de la base de datos nunca se expone.
 *
 * @param valor UUID del cliente
 */
public record ClienteId(UUID valor) {

    /** Valida que exista. */
    public ClienteId {
        Objects.requireNonNull(valor, "clienteId");
    }

    /**
     * Genera un identificador nuevo.
     *
     * @return identificador aleatorio
     */
    public static ClienteId nuevo() {
        return new ClienteId(UUID.randomUUID());
    }

    /**
     * Interpreta un identificador recibido desde fuera.
     *
     * <p>Un texto que no es UUID se trata como un cliente inexistente, sin reflejar el valor recibido.
     *
     * @param texto UUID en texto
     * @return identificador
     * @throws ClienteNoEncontradoException si el texto no es un UUID
     */
    public static ClienteId de(String texto) {
        if (texto == null) {
            throw new ClienteNoEncontradoException();
        }
        try {
            return new ClienteId(UUID.fromString(texto));
        } catch (IllegalArgumentException e) {
            throw new ClienteNoEncontradoException();
        }
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
