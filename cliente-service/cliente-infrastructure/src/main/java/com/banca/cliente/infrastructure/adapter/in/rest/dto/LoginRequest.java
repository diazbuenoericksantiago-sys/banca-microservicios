package com.banca.cliente.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credenciales de acceso.
 *
 * @param usuario identificacion del cliente o usuario del operador
 * @param contrasena contrasena
 */
@Schema(description = "Credenciales de acceso")
public record LoginRequest(
        @Schema(example = "1000000001") @NotBlank @Size(max = 50)
        String usuario,

        @Schema(example = "1234", accessMode = Schema.AccessMode.WRITE_ONLY) @NotBlank @Size(max = 72)
        String contrasena) {

    @Override
    public String toString() {
        return "LoginRequest[usuario=****, contrasena=****]";
    }
}
