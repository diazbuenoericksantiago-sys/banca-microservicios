package com.banca.cliente.infrastructure.adapter.in.rest.dto;

/**
 * Token de acceso emitido.
 *
 * @param accessToken JWT firmado
 * @param tokenType siempre {@code Bearer}
 * @param expiresIn segundos de vigencia
 * @param rol rol del usuario
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, String rol) {

    @Override
    public String toString() {
        return "TokenResponse[accessToken=****, rol=" + rol + "]";
    }
}
