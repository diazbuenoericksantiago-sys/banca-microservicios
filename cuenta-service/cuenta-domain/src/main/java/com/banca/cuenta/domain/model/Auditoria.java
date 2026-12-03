package com.banca.cuenta.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Datos de ciclo de vida de una cuenta.
 *
 * @param creadoEn instante de creacion
 * @param actualizadoEn instante de la ultima modificacion
 * @param version version para control de concurrencia optimista
 */
public record Auditoria(Instant creadoEn, Instant actualizadoEn, long version) {

    /** Valida los datos obligatorios. */
    public Auditoria {
        Objects.requireNonNull(creadoEn, "creadoEn");
        Objects.requireNonNull(actualizadoEn, "actualizadoEn");
    }

    /**
     * Auditoria de una cuenta recien abierta.
     *
     * @param ahora instante de creacion
     * @return auditoria en version 0
     */
    public static Auditoria nueva(Instant ahora) {
        return new Auditoria(ahora, ahora, 0);
    }

    Auditoria tocar(Instant ahora) {
        return new Auditoria(creadoEn, ahora, version);
    }
}
