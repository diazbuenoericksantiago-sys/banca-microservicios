package com.banca.cliente.application.model;

/**
 * Token de acceso emitido.
 *
 * @param token JWT firmado
 * @param expiraEnSegundos segundos de vigencia
 * @param rol rol del usuario autenticado
 */
public record TokenEmitido(String token, long expiraEnSegundos, Rol rol) {

    @Override
    public String toString() {
        return "TokenEmitido[token=****, expiraEnSegundos=" + expiraEnSegundos + ", rol=" + rol + "]";
    }
}
