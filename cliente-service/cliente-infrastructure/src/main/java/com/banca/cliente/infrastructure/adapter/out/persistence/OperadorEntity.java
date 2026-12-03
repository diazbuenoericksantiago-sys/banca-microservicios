package com.banca.cliente.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.OptimisticLock;

/** Tabla {@code operador}: usuarios internos con rol de administrador. */
@Entity
@Table(name = "operador")
public class OperadorEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false, length = 50)
    private String usuario;

    @Column(nullable = false, length = 100)
    private String contrasena;

    @OptimisticLock(excluded = true)
    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @OptimisticLock(excluded = true)
    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;

    @Version
    private Long version;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getContrasena() {
        return contrasena;
    }

    public void setContrasena(String contrasena) {
        this.contrasena = contrasena;
    }

    public int getIntentosFallidos() {
        return intentosFallidos;
    }

    public void setIntentosFallidos(int intentosFallidos) {
        this.intentosFallidos = intentosFallidos;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public void setBloqueadoHasta(Instant bloqueadoHasta) {
        this.bloqueadoHasta = bloqueadoHasta;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
