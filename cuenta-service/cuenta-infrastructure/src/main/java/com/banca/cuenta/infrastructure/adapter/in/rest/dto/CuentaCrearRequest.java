package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/**
 * Alta de cuenta.
 *
 * @param numeroCuenta numero de cuenta (6 a 20 digitos)
 * @param tipo Ahorros o Corriente
 * @param saldoInicial saldo de apertura, no negativo
 * @param estado estado inicial (por defecto activa)
 * @param clienteId titular
 */
public record CuentaCrearRequest(
        @Schema(example = "478758")
        @NotBlank
        @Pattern(regexp = Patrones.NUMERO_CUENTA, message = Patrones.FORMATO_INVALIDO)
        String numeroCuenta,

        @Schema(example = "Ahorros")
        @NotBlank
        @Pattern(regexp = Patrones.TIPO_CUENTA, message = "debe ser Ahorros o Corriente")
        String tipo,

        @Schema(example = "2000.00") @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2)
        BigDecimal saldoInicial,

        @Schema(example = "true") Boolean estado,

        @Schema(example = "6f1c2a9e-4b7d-4c1e-9a1f-3e2d1c0b9a87")
        @NotBlank
        @Pattern(regexp = Patrones.UUID, message = Patrones.FORMATO_INVALIDO)
        String clienteId) {}
