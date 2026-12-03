package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import java.time.Instant;

/**
 * Fila de la consulta del estado de cuenta: una cuenta con uno de sus movimientos del periodo. Una cuenta sin
 * movimientos en el periodo aparece una vez, con {@code movimiento} nulo.
 *
 * @param numeroCuenta cuenta
 * @param tipo tipo de cuenta
 * @param saldoInicial saldo de apertura
 * @param saldoDisponible saldo actual
 * @param estado estado de la cuenta
 * @param movimiento movimiento del periodo, o {@code null}
 */
public record FilaReporte(
        NumeroCuenta numeroCuenta,
        TipoCuenta tipo,
        Dinero saldoInicial,
        Dinero saldoDisponible,
        boolean estado,
        Detalle movimiento) {

    /**
     * Movimiento dentro de una fila del reporte.
     *
     * @param movimientoId identificador
     * @param fecha instante
     * @param valor valor con signo
     * @param saldo saldo resultante
     * @param descripcion descripcion
     */
    public record Detalle(MovimientoId movimientoId, Instant fecha, Dinero valor, Dinero saldo, String descripcion) {}
}
