package com.banca.cliente.application.port.out;

import com.banca.cliente.application.model.Rol;
import com.banca.cliente.application.model.TokenEmitido;

/** Emision de tokens de acceso firmados. */
public interface TokenIssuerPort {

    /**
     * Emite un token de acceso de vida corta.
     *
     * @param sujeto identificador publico del usuario (claim {@code sub})
     * @param rol rol del usuario
     * @return token emitido
     */
    TokenEmitido emitir(String sujeto, Rol rol);
}
