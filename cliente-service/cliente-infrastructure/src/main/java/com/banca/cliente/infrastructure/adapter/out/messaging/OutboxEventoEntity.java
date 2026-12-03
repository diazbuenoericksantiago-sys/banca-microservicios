package com.banca.cliente.infrastructure.adapter.out.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Tabla {@code outbox_evento}: eventos pendientes de publicar, escritos en la misma transaccion del cambio. */
@Entity
@Table(name = "outbox_evento")
public class OutboxEventoEntity {

    @Id
    private UUID id;

    @Column(name = "agregado_id", nullable = false, updatable = false)
    private UUID agregadoId;

    @Column(nullable = false, updatable = false, length = 100)
    private String tipo;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private String payload;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "publicado_en")
    private Instant publicadoEn;

    @Column(nullable = false)
    private int intentos;

    /** Constructor requerido por JPA. */
    protected OutboxEventoEntity() {}

    /**
     * Crea un evento pendiente.
     *
     * @param id identificador del evento (CloudEvents {@code id})
     * @param agregadoId cliente afectado; es la llave de particion en Kafka
     * @param tipo tipo del evento
     * @param payload evento serializado
     * @param creadoEn instante de ocurrencia
     */
    public OutboxEventoEntity(UUID id, UUID agregadoId, String tipo, String payload, Instant creadoEn) {
        this.id = id;
        this.agregadoId = agregadoId;
        this.tipo = tipo;
        this.payload = payload;
        this.creadoEn = creadoEn;
    }

    /**
     * Marca el evento como publicado.
     *
     * @param instante instante de la confirmacion del broker
     */
    public void marcarPublicado(Instant instante) {
        this.publicadoEn = instante;
        this.intentos++;
    }

    /** Registra un intento fallido de publicacion. */
    public void registrarFallo() {
        this.intentos++;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAgregadoId() {
        return agregadoId;
    }

    public String getTipo() {
        return tipo;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getPublicadoEn() {
        return publicadoEn;
    }

    public int getIntentos() {
        return intentos;
    }
}
