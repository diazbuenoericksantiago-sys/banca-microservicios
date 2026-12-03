package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.domain.model.TipoCuenta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Tabla {@code cuenta}. La PK interna no se expone: la API usa el numero de cuenta. */
@Entity
@Table(name = "cuenta")
public class CuentaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "cuenta_seq")
    @SequenceGenerator(name = "cuenta_seq", sequenceName = "cuenta_seq", allocationSize = 50)
    private Long id;

    @Column(name = "numero_cuenta", nullable = false, unique = true, updatable = false, length = 20)
    private String numeroCuenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoCuenta tipo;

    @Column(name = "saldo_inicial", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal saldoInicial;

    @Column(name = "saldo_disponible", nullable = false, precision = 19, scale = 2)
    private BigDecimal saldoDisponible;

    @Column(nullable = false)
    private boolean estado;

    @Column(name = "cliente_id", nullable = false, updatable = false)
    private UUID clienteId;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @Version
    private Long version;

    /** @return id interno */
    public Long getId() {
        return id;
    }

    /** @return numero de cuenta */
    public String getNumeroCuenta() {
        return numeroCuenta;
    }

    /** @param numeroCuenta numero de cuenta */
    public void setNumeroCuenta(String numeroCuenta) {
        this.numeroCuenta = numeroCuenta;
    }

    /** @return tipo */
    public TipoCuenta getTipo() {
        return tipo;
    }

    /** @param tipo tipo */
    public void setTipo(TipoCuenta tipo) {
        this.tipo = tipo;
    }

    /** @return saldo inicial */
    public BigDecimal getSaldoInicial() {
        return saldoInicial;
    }

    /** @param saldoInicial saldo inicial */
    public void setSaldoInicial(BigDecimal saldoInicial) {
        this.saldoInicial = saldoInicial;
    }

    /** @return saldo disponible */
    public BigDecimal getSaldoDisponible() {
        return saldoDisponible;
    }

    /** @param saldoDisponible saldo disponible */
    public void setSaldoDisponible(BigDecimal saldoDisponible) {
        this.saldoDisponible = saldoDisponible;
    }

    /** @return estado */
    public boolean isEstado() {
        return estado;
    }

    /** @param estado estado */
    public void setEstado(boolean estado) {
        this.estado = estado;
    }

    /** @return titular */
    public UUID getClienteId() {
        return clienteId;
    }

    /** @param clienteId titular */
    public void setClienteId(UUID clienteId) {
        this.clienteId = clienteId;
    }

    /** @return instante de creacion */
    public Instant getCreadoEn() {
        return creadoEn;
    }

    /** @param creadoEn instante de creacion */
    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }

    /** @return ultima modificacion */
    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    /** @param actualizadoEn ultima modificacion */
    public void setActualizadoEn(Instant actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }

    /** @return version optimista */
    public Long getVersion() {
        return version;
    }
}
