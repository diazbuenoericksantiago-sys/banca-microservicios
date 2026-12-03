package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.Movimiento;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import java.time.Instant;

/**
 * Vista de un movimiento para la capa de entrada.
 *
 * @param movimientoId identificador publico
 * @param numeroCuenta cuenta
 * @param fecha instante del registro
 * @param tipo deposito o retiro
 * @param valor valor con signo
 * @param saldo saldo resultante
 * @param descripcion descripcion
 * @param reversoDe movimiento revertido, o {@code null}
 */
public record MovimientoResultado(
        MovimientoId movimientoId,
        NumeroCuenta numeroCuenta,
        Instant fecha,
        TipoMovimiento tipo,
        Dinero valor,
        Dinero saldo,
        String descripcion,
        MovimientoId reversoDe) {

    /**
     * Construye la vista a partir del movimiento.
     *
     * @param movimiento movimiento
     * @return vista
     */
    public static MovimientoResultado de(Movimiento movimiento) {
        return new MovimientoResultado(
                movimiento.getMovimientoId(),
                movimiento.getNumeroCuenta(),
                movimiento.getFecha(),
                movimiento.getTipo(),
                movimiento.getValor(),
                movimiento.getSaldo(),
                movimiento.getDescripcion(),
                movimiento.getReversoDe());
    }
}
