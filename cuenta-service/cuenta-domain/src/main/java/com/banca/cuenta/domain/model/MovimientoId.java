package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import java.util.Objects;
import java.util.UUID;

/**
 * Identificador publico y opaco de un movimiento.
 *
 * @param valor UUID del movimiento
 */
public record MovimientoId(UUID valor) {

    /** Valida que exista. */
    public MovimientoId {
        Objects.requireNonNull(valor, "valor");
    }

    /**
     * Genera un identificador nuevo.
     *
     * @return identificador aleatorio
     */
    public static MovimientoId nuevo() {
        return new MovimientoId(UUID.randomUUID());
    }

    /**
     * Interpreta un identificador recibido en la URL. Un valor mal formado se trata como inexistente.
     *
     * @param valor texto con formato UUID
     * @return identificador
     */
    public static MovimientoId de(String valor) {
        if (valor == null) {
            throw new MovimientoNoEncontradoException();
        }
        try {
            return new MovimientoId(UUID.fromString(valor));
        } catch (IllegalArgumentException e) {
            throw new MovimientoNoEncontradoException();
        }
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
