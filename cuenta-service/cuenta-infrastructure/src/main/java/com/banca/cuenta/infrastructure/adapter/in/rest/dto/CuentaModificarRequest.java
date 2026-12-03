package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

/**
 * Modificacion parcial (PATCH) de una cuenta: solo cambian los campos enviados.
 *
 * @param tipo Ahorros o Corriente
 * @param estado estado
 */
public record CuentaModificarRequest(
        @Schema(example = "Corriente") @Pattern(regexp = Patrones.TIPO_CUENTA, message = "debe ser Ahorros o Corriente")
        String tipo,

        @Schema(example = "false") Boolean estado) {}
