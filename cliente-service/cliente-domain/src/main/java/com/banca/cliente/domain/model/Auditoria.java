package com.banca.cliente.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Datos de ciclo de vida de un agregado.
 *
 * @param creadoEn instante de creacion
 * @param actualizadoEn instante de la ultima modificacion
 * @param eliminadoEn instante de la eliminacion logica, o {@code null}
 * @param version version para control de concurrencia optimista
 */
public record Auditoria(Instant creadoEn, Instant actualizadoEn, Instant eliminadoEn, long version) {

    /** Valida los datos obligatorios. */
    public Auditoria {
        Objects.requireNonNull(creadoEn, "creadoEn");
        Objects.requireNonNull(actualizadoEn, "actualizadoEn");
    }

    /**
     * Auditoria de un agregado recien creado.
     *
     * @param ahora instante de creacion
     * @return auditoria en version 0
     */
    public static Auditoria nueva(Instant ahora) {
        return new Auditoria(ahora, ahora, null, 0);
    }
}
