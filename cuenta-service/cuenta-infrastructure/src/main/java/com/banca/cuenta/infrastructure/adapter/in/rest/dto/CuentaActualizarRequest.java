package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Reemplazo (PUT) de los datos editables de una cuenta. El saldo inicial no es editable.
 *
 * @param tipo Ahorros o Corriente
 * @param estado estado
 */
public record CuentaActualizarRequest(
        @Schema(example = "Corriente")
        @NotBlank
        @Pattern(regexp = Patrones.TIPO_CUENTA, message = "debe ser Ahorros o Corriente")
        String tipo,

        @Schema(example = "true") @NotNull Boolean estado) {}
