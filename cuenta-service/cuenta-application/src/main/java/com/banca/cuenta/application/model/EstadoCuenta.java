package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Reporte "Estado de cuenta" (F4): cliente, cuentas con sus saldos y detalle de movimientos del periodo.
 *
 * @param clienteId cliente
 * @param cliente nombre del cliente
 * @param fechaInicio primer dia del periodo
 * @param fechaFin ultimo dia del periodo (inclusive)
 * @param cuentas cuentas del cliente
 */
public record EstadoCuenta(
        ClienteId clienteId, String cliente, LocalDate fechaInicio, LocalDate fechaFin, List<CuentaEstado> cuentas) {

    /** Copia defensiva. */
    public EstadoCuenta {
        cuentas = List.copyOf(cuentas);
    }

    /**
     * Cuenta dentro del reporte.
     *
     * @param numeroCuenta numero
     * @param tipo tipo
     * @param saldoInicial saldo de apertura
     * @param saldoDisponible saldo actual
     * @param estado estado
     * @param totalCreditos suma de depositos del periodo
     * @param totalDebitos suma de retiros del periodo (negativa)
     * @param movimientos movimientos del periodo en orden cronologico
     */
    public record CuentaEstado(
            NumeroCuenta numeroCuenta,
            TipoCuenta tipo,
            Dinero saldoInicial,
            Dinero saldoDisponible,
            boolean estado,
            Dinero totalCreditos,
            Dinero totalDebitos,
            List<MovimientoEstado> movimientos) {

        /** Copia defensiva. */
        public CuentaEstado {
            movimientos = List.copyOf(movimientos);
        }
    }

    /**
     * Movimiento dentro del reporte.
     *
     * @param movimientoId identificador
     * @param fecha instante
     * @param tipo deposito o retiro
     * @param valor valor con signo
     * @param saldo saldo resultante
     * @param descripcion descripcion
     */
    public record MovimientoEstado(
            MovimientoId movimientoId,
            Instant fecha,
            TipoMovimiento tipo,
            Dinero valor,
            Dinero saldo,
            String descripcion) {}
}
