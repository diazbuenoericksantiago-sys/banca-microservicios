package com.banca.cliente.domain.exception;

/**
 * Autenticacion fallida.
 *
 * <p>Usuario inexistente, contrasena incorrecta, usuario inactivo y usuario bloqueado producen el mismo error para
 * no permitir la enumeracion de usuarios.
 */
public final class CredencialesInvalidasException extends ClienteDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public CredencialesInvalidasException() {
        super("CREDENCIALES_INVALIDAS", "Usuario o contrasena incorrectos");
    }
}
