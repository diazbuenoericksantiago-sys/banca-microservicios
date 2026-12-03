package com.banca.cuenta.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/** Tabla {@code idempotencia}: solicitudes de movimiento ya procesadas, por usuario y clave. */
@Entity
@Table(name = "idempotencia")
@IdClass(IdempotenciaEntity.Clave.class)
public class IdempotenciaEntity {

    @Id
    @Column(length = 64)
    private String sujeto;

    @Id
    private UUID clave;

    @Column(nullable = false, length = 64)
    private String huella;

    @Column(name = "movimiento_id", nullable = false)
    private UUID movimientoId;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    /** Constructor para JPA. */
    protected IdempotenciaEntity() {}

    /**
     * Crea el registro.
     *
     * @param sujeto usuario
     * @param clave clave de idempotencia
     * @param huella hash del contenido
     * @param movimientoId movimiento creado
     * @param creadoEn instante
     */
    public IdempotenciaEntity(String sujeto, UUID clave, String huella, UUID movimientoId, Instant creadoEn) {
        this.sujeto = sujeto;
        this.clave = clave;
        this.huella = huella;
        this.movimientoId = movimientoId;
        this.creadoEn = creadoEn;
    }

    /** @return usuario */
    public String getSujeto() {
        return sujeto;
    }

    /** @return clave */
    public UUID getClave() {
        return clave;
    }

    /** @return hash del contenido */
    public String getHuella() {
        return huella;
    }

    /** @return movimiento creado */
    public UUID getMovimientoId() {
        return movimientoId;
    }

    /** @return instante */
    public Instant getCreadoEn() {
        return creadoEn;
    }

    /**
     * Clave compuesta.
     *
     * @param sujeto usuario
     * @param clave clave de idempotencia
     */
    public record Clave(String sujeto, UUID clave) implements Serializable {}
}
