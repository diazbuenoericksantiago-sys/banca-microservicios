package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import java.util.Objects;
import java.util.UUID;

/**
 * Identificador publico del cliente, replicado desde cliente-service. Coincide con el {@code sub} del JWT.
 *
 * @param valor UUID del cliente
 */
public record ClienteId(UUID valor) {

    /** Valida que exista. */
    public ClienteId {
        Objects.requireNonNull(valor, "valor");
    }

    /**
     * Interpreta un identificador recibido como texto.
     *
     * @param valor texto con formato UUID
     * @return identificador
     */
    public static ClienteId de(String valor) {
        if (valor == null) {
            throw new DatoInvalidoException("clienteId", "es obligatorio");
        }
        try {
            return new ClienteId(UUID.fromString(valor));
        } catch (IllegalArgumentException e) {
            throw new DatoInvalidoException("clienteId", "debe ser un UUID");
        }
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
