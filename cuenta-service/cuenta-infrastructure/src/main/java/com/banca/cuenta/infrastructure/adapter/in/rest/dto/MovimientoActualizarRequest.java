package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Actualizacion de metadatos de un movimiento. Los datos financieros no se editan: se corrigen con un reverso.
 *
 * @param descripcion descripcion nueva
 */
public record MovimientoActualizarRequest(
        @Schema(example = "Retiro en cajero automatico")
        @NotBlank
        @Pattern(regexp = Patrones.DESCRIPCION, message = Patrones.FORMATO_INVALIDO)
        String descripcion) {}
