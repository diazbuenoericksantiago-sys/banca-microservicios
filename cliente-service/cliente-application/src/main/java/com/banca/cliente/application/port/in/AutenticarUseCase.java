package com.banca.cliente.application.port.in;

import com.banca.cliente.application.model.Credenciales;
import com.banca.cliente.application.model.TokenEmitido;

/** Autenticacion de clientes y operadores. */
public interface AutenticarUseCase {

    /**
     * Valida las credenciales y emite un token de acceso.
     *
     * @param credenciales usuario y contrasena
     * @return token de acceso
     * @throws com.banca.cliente.domain.exception.CredencialesInvalidasException si no se puede autenticar
     */
    TokenEmitido autenticar(Credenciales credenciales);
}
