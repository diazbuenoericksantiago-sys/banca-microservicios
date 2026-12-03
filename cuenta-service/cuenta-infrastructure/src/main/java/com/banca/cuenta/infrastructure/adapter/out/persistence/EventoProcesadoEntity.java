package com.banca.cuenta.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Tabla {@code evento_procesado}: ids de eventos ya consumidos (Idempotent Consumer). */
@Entity
@Table(name = "evento_procesado")
public class EventoProcesadoEntity {

    @Id
    @Column(name = "evento_id")
    private UUID eventoId;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    /** Constructor para JPA. */
    protected EventoProcesadoEntity() {}

    /** @return id del evento */
    public UUID getEventoId() {
        return eventoId;
    }

    /** @return instante del procesamiento */
    public Instant getProcesadoEn() {
        return procesadoEn;
    }
}
