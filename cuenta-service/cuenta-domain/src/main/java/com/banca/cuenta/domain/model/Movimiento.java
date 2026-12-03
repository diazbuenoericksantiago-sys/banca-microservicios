package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import java.time.Instant;
import java.util.Objects;

/**
 * Movimiento de una cuenta. Los datos financieros (valor, saldo resultante, fecha) son inmutables: un error se corrige
 * con un movimiento de reverso, nunca editando el original. Solo la descripcion admite cambios.
 */
public final class Movimiento {

    private final MovimientoId movimientoId;
    private final NumeroCuenta numeroCuenta;
    private final Instant fecha;
    private final Dinero valor;
    private final Dinero saldo;
    private String descripcion;
    private final MovimientoId reversoDe;

    private Movimiento(
            MovimientoId movimientoId,
            NumeroCuenta numeroCuenta,
            Instant fecha,
            Dinero valor,
            Dinero saldo,
            String descripcion,
            MovimientoId reversoDe) {
        this.movimientoId = Objects.requireNonNull(movimientoId, "movimientoId");
        this.numeroCuenta = Objects.requireNonNull(numeroCuenta, "numeroCuenta");
        this.fecha = Objects.requireNonNull(fecha, "fecha");
        this.valor = Objects.requireNonNull(valor, "valor");
        this.saldo = Objects.requireNonNull(saldo, "saldo");
        this.descripcion = descripcion;
        this.reversoDe = reversoDe;
    }

    static Movimiento nuevo(
            NumeroCuenta numeroCuenta,
            Dinero valor,
            Dinero saldo,
            String descripcion,
            MovimientoId reversoDe,
            Instant fecha) {
        return new Movimiento(MovimientoId.nuevo(), numeroCuenta, fecha, valor, saldo, descripcion, reversoDe);
    }

    /**
     * Reconstruye un movimiento desde su almacenamiento.
     *
     * @param movimientoId identificador publico
     * @param numeroCuenta cuenta del movimiento
     * @param fecha instante en que se registro
     * @param valor valor con signo
     * @param saldo saldo de la cuenta despues del movimiento
     * @param descripcion descripcion
     * @param reversoDe movimiento revertido, o {@code null}
     * @return movimiento
     */
    public static Movimiento reconstituir(
            MovimientoId movimientoId,
            NumeroCuenta numeroCuenta,
            Instant fecha,
            Dinero valor,
            Dinero saldo,
            String descripcion,
            MovimientoId reversoDe) {
        return new Movimiento(movimientoId, numeroCuenta, fecha, valor, saldo, descripcion, reversoDe);
    }

    /**
     * Cambia la descripcion (unico dato editable).
     *
     * @param nueva descripcion nueva
     */
    public void cambiarDescripcion(String nueva) {
        String validada = Descripcion.validar(nueva);
        if (validada == null) {
            throw new DatoInvalidoException("descripcion", "es obligatoria");
        }
        this.descripcion = validada;
    }

    /**
     * Tipo derivado del signo del valor.
     *
     * @return deposito o retiro
     */
    public TipoMovimiento getTipo() {
        return TipoMovimiento.de(valor);
    }

    /**
     * Indica si este movimiento compensa a otro.
     *
     * @return {@code true} si es un reverso
     */
    public boolean esReverso() {
        return reversoDe != null;
    }

    /**
     * Identificador publico.
     *
     * @return identificador
     */
    public MovimientoId getMovimientoId() {
        return movimientoId;
    }

    /**
     * Cuenta del movimiento.
     *
     * @return numero de cuenta
     */
    public NumeroCuenta getNumeroCuenta() {
        return numeroCuenta;
    }

    /**
     * Instante del registro (lo asigna el servidor).
     *
     * @return fecha
     */
    public Instant getFecha() {
        return fecha;
    }

    /**
     * Valor con signo.
     *
     * @return valor
     */
    public Dinero getValor() {
        return valor;
    }

    /**
     * Saldo de la cuenta inmediatamente despues del movimiento.
     *
     * @return saldo resultante
     */
    public Dinero getSaldo() {
        return saldo;
    }

    /**
     * Descripcion.
     *
     * @return descripcion
     */
    public String getDescripcion() {
        return descripcion;
    }

    /**
     * Movimiento que este revierte.
     *
     * @return identificador revertido, o {@code null}
     */
    public MovimientoId getReversoDe() {
        return reversoDe;
    }

    @Override
    public String toString() {
        return "Movimiento[movimientoId=" + movimientoId + ", numeroCuenta=" + numeroCuenta + ", tipo=" + getTipo()
                + "]";
    }
}
