package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/**
 * Registro de un movimiento. El tipo se deriva del signo: positivo es deposito, negativo es retiro.
 *
 * @param numeroCuenta cuenta
 * @param valor valor con signo, maximo 2 decimales
 * @param descripcion descripcion opcional
 */
public record MovimientoRequest(
        @Schema(example = "478758")
        @NotBlank
        @Pattern(regexp = Patrones.NUMERO_CUENTA, message = Patrones.FORMATO_INVALIDO)
        String numeroCuenta,

        @Schema(example = "-575.00") @NotNull @Digits(integer = 17, fraction = 2)
        BigDecimal valor,

        @Schema(example = "Retiro en ventanilla")
        @Pattern(regexp = Patrones.DESCRIPCION, message = Patrones.FORMATO_INVALIDO)
        String descripcion) {}
