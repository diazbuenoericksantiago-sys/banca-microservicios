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
 * Alta de un cliente.
 *
 * @param nombre nombre completo
 * @param genero genero
 * @param edad edad (18 a 120)
 * @param identificacion cedula o RUC
 * @param direccion direccion
 * @param telefono telefono
 * @param contrasena contrasena (nunca se devuelve)
 * @param estado estado inicial; por defecto activo
 */
@Schema(description = "Alta de un cliente")
public record ClienteCrearRequest(
        @Schema(example = "Jose Lema")
        @NotBlank
        @Size(max = 120)
        @Pattern(regexp = Patrones.NOMBRE, message = Patrones.FORMATO_INVALIDO)
        String nombre,

        @Schema(example = "MASCULINO") @NotNull Genero genero,
        @Schema(example = "35") @NotNull @Min(18) @Max(120) Integer edad,

        @Schema(example = "1000000001")
        @NotBlank
        @Pattern(regexp = Patrones.IDENTIFICACION, message = Patrones.FORMATO_INVALIDO)
        String identificacion,

        @Schema(example = "Otavalo sn y principal")
        @NotBlank
        @Size(max = 200)
        @Pattern(regexp = Patrones.DIRECCION, message = Patrones.FORMATO_INVALIDO)
        String direccion,

        @Schema(example = "098254785")
        @NotBlank
        @Pattern(regexp = Patrones.TELEFONO, message = Patrones.FORMATO_INVALIDO)
        String telefono,

        @Schema(example = "1234", accessMode = Schema.AccessMode.WRITE_ONLY) @NotBlank @Size(max = 72)
        String contrasena,

        @Schema(example = "true") Boolean estado) {

    @Override
    public String toString() {
        return "ClienteCrearRequest[contrasena=****]";
    }
}
