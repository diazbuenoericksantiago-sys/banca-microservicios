package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.domain.model.TipoMovimiento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Tabla {@code movimiento}. Los datos financieros no son actualizables ({@code updatable = false}). */
@Entity
@Table(name = "movimiento")
public class MovimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "movimiento_seq")
    @SequenceGenerator(name = "movimiento_seq", sequenceName = "movimiento_seq", allocationSize = 50)
    private Long id;

    @Column(name = "movimiento_id", nullable = false, unique = true, updatable = false)
    private UUID movimientoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false, updatable = false)
    private CuentaEntity cuenta;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private TipoMovimiento tipo;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal saldo;

    @Column(length = 200)
    private String descripcion;

    @Column(name = "reverso_de", unique = true, updatable = false)
    private UUID reversoDe;

    /** @return identificador publico */
    public UUID getMovimientoId() {
        return movimientoId;
    }

    /** @param movimientoId identificador publico */
    public void setMovimientoId(UUID movimientoId) {
        this.movimientoId = movimientoId;
    }

    /** @return cuenta */
    public CuentaEntity getCuenta() {
        return cuenta;
    }

    /** @param cuenta cuenta */
    public void setCuenta(CuentaEntity cuenta) {
        this.cuenta = cuenta;
    }

    /** @return fecha */
    public Instant getFecha() {
        return fecha;
    }

    /** @param fecha fecha */
    public void setFecha(Instant fecha) {
        this.fecha = fecha;
    }

    /** @return tipo */
    public TipoMovimiento getTipo() {
        return tipo;
    }

    /** @param tipo tipo */
    public void setTipo(TipoMovimiento tipo) {
        this.tipo = tipo;
    }

    /** @return valor con signo */
    public BigDecimal getValor() {
        return valor;
    }

    /** @param valor valor con signo */
    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    /** @return saldo resultante */
    public BigDecimal getSaldo() {
        return saldo;
    }

    /** @param saldo saldo resultante */
    public void setSaldo(BigDecimal saldo) {
        this.saldo = saldo;
    }

    /** @return descripcion */
    public String getDescripcion() {
        return descripcion;
    }

    /** @param descripcion descripcion */
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    /** @return movimiento revertido */
    public UUID getReversoDe() {
        return reversoDe;
    }

    /** @param reversoDe movimiento revertido */
    public void setReversoDe(UUID reversoDe) {
        this.reversoDe = reversoDe;
    }
}
