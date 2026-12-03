package com.banca.cliente.infrastructure.adapter.in.rest.dto;

import com.banca.cliente.domain.model.Genero;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Modificacion parcial (PATCH): solo se envian los campos que cambian. Un cliente solo puede enviar direccion,
 * telefono y contrasena.
 *
 * @param nombre nombre completo
 * @param genero genero
 * @param edad edad
 * @param direccion direccion
 * @param telefono telefono
 * @param estado estado
 * @param contrasena contrasena nueva
 */
@Schema(description = "Modificacion parcial de un cliente")
public record ClienteModificarRequest(
        @Size(max = 120) @Pattern(regexp = Patrones.NOMBRE, message = Patrones.FORMATO_INVALIDO)
        String nombre,

        Genero genero,
        @Min(18) @Max(120) Integer edad,

        @Size(max = 200) @Pattern(regexp = Patrones.DIRECCION, message = Patrones.FORMATO_INVALIDO)
        String direccion,

        @Pattern(regexp = Patrones.TELEFONO, message = Patrones.FORMATO_INVALIDO)
        String telefono,

        Boolean estado,

        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY) @Size(min = 1, max = 72)
        String contrasena) {

    @Override
    public String toString() {
        return "ClienteModificarRequest[contrasena=****]";
    }
}
