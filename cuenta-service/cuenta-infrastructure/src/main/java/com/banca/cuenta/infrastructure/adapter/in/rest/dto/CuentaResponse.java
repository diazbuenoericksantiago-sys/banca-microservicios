package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Cuenta.
 *
 * @param numeroCuenta numero
 * @param tipo Ahorros o Corriente
 * @param saldoInicial saldo de apertura
 * @param saldoDisponible saldo actual
 * @param estado estado
 * @param clienteId titular
 */
public record CuentaResponse(
        @Schema(example = "478758") String numeroCuenta,
        @Schema(example = "Ahorros") String tipo,
        @Schema(example = "2000.00") BigDecimal saldoInicial,
        @Schema(example = "1425.00") BigDecimal saldoDisponible,
        boolean estado,
        String clienteId) {}
