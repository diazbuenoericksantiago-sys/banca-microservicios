package com.banca.cliente.infrastructure.adapter.in.rest.dto;

import com.banca.cliente.domain.model.Genero;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Reemplazo completo de un cliente (PUT). La identificacion no se modifica; la contrasena es opcional.
 *
 * @param nombre nombre completo
 * @param genero genero
 * @param edad edad
 * @param direccion direccion
 * @param telefono telefono
 * @param estado estado
 * @param contrasena contrasena nueva (opcional)
 */
@Schema(description = "Reemplazo completo de un cliente")
public record ClienteReemplazarRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = Patrones.NOMBRE, message = Patrones.FORMATO_INVALIDO)
        String nombre,

        @NotNull Genero genero,
        @NotNull @Min(18) @Max(120) Integer edad,

        @NotBlank @Size(max = 200) @Pattern(regexp = Patrones.DIRECCION, message = Patrones.FORMATO_INVALIDO)
        String direccion,

        @NotBlank @Pattern(regexp = Patrones.TELEFONO, message = Patrones.FORMATO_INVALIDO)
        String telefono,

        @NotNull Boolean estado,

        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY) @Size(min = 1, max = 72)
        String contrasena) {

    @Override
    public String toString() {
        return "ClienteReemplazarRequest[contrasena=****]";
    }
}
