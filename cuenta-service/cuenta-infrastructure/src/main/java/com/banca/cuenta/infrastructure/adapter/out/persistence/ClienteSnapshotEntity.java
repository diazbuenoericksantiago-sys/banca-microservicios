package com.banca.cuenta.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Tabla {@code cliente_snapshot}: replica local de lectura de los clientes (sin datos sensibles). */
@Entity
@Table(name = "cliente_snapshot")
public class ClienteSnapshotEntity {

    @Id
    @Column(name = "cliente_id")
    private UUID clienteId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false)
    private boolean estado;

    @Column(nullable = false)
    private boolean eliminado;

    @Column(name = "version_cliente", nullable = false)
    private long versionCliente;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    /** Constructor para JPA. */
    protected ClienteSnapshotEntity() {}

    /**
     * Crea la fila.
     *
     * @param clienteId cliente
     */
    public ClienteSnapshotEntity(UUID clienteId) {
        this.clienteId = clienteId;
    }

    /**
     * Reemplaza los datos.
     *
     * @param nombre nombre
     * @param estado estado
     * @param eliminado eliminado
     * @param versionCliente version en el origen
     * @param actualizadoEn instante de la sincronizacion
     */
    public void actualizar(
            String nombre, boolean estado, boolean eliminado, long versionCliente, Instant actualizadoEn) {
        this.nombre = nombre;
        this.estado = estado;
        this.eliminado = eliminado;
        this.versionCliente = versionCliente;
        this.actualizadoEn = actualizadoEn;
    }

    /** @return cliente */
    public UUID getClienteId() {
        return clienteId;
    }

    /** @return nombre */
    public String getNombre() {
        return nombre;
    }

    /** @return estado */
    public boolean isEstado() {
        return estado;
    }

    /** @return eliminado */
    public boolean isEliminado() {
        return eliminado;
    }

    /** @return version en el origen */
    public long getVersionCliente() {
        return versionCliente;
    }
}
