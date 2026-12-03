package com.banca.cuenta.domain.exception;

/** El cliente no existe o no es accesible para el usuario autenticado. */
public final class ClienteNoEncontradoException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public ClienteNoEncontradoException() {
        super("CLIENTE_NO_ENCONTRADO", "El cliente no existe");
    }
}
