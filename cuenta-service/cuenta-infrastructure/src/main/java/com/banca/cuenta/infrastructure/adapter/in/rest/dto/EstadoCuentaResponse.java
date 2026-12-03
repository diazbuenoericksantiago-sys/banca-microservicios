package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Reporte "Estado de cuenta" en formato anidado.
 *
 * @param clienteId cliente
 * @param cliente nombre del cliente
 * @param fechaInicio primer dia del periodo
 * @param fechaFin ultimo dia del periodo
 * @param cuentas cuentas con saldos y movimientos
 */
public record EstadoCuentaResponse(
        String clienteId,
        @Schema(example = "Marianela Montalvo") String cliente,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        List<Cuenta> cuentas) {

    /**
     * Cuenta del reporte.
     *
     * @param numeroCuenta numero
     * @param tipo tipo
     * @param saldoInicial saldo de apertura
     * @param saldoDisponible saldo actual
     * @param estado estado
     * @param totalCreditos depositos del periodo
     * @param totalDebitos retiros del periodo
     * @param movimientos movimientos del periodo
     */
    public record Cuenta(
            String numeroCuenta,
            String tipo,
            BigDecimal saldoInicial,
            BigDecimal saldoDisponible,
            boolean estado,
            BigDecimal totalCreditos,
            BigDecimal totalDebitos,
            List<Movimiento> movimientos) {}

    /**
     * Movimiento del reporte.
     *
     * @param movimientoId identificador
     * @param fecha instante (UTC)
     * @param tipo DEPOSITO o RETIRO
     * @param valor valor con signo
     * @param saldo saldo resultante
     * @param descripcion descripcion
     */
    public record Movimiento(
            String movimientoId, Instant fecha, String tipo, BigDecimal valor, BigDecimal saldo, String descripcion) {}
}
