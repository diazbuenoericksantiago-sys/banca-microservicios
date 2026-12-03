package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fila del reporte en formato plano, con las columnas del enunciado.
 *
 * @param fecha dia del movimiento (hora local del banco)
 * @param cliente nombre del cliente
 * @param numeroCuenta cuenta
 * @param tipo tipo de cuenta
 * @param saldoInicial saldo de apertura de la cuenta
 * @param estado estado de la cuenta
 * @param movimiento valor del movimiento
 * @param saldoDisponible saldo despues del movimiento
 */
public record ReporteFilaResponse(
        @Schema(example = "2022-02-10") LocalDate fecha,
        @Schema(example = "Marianela Montalvo") String cliente,
        @Schema(example = "225487") String numeroCuenta,
        @Schema(example = "Corriente") String tipo,
        @Schema(example = "100.00") BigDecimal saldoInicial,
        boolean estado,
        @Schema(example = "600.00") BigDecimal movimiento,
        @Schema(example = "700.00") BigDecimal saldoDisponible) {}
