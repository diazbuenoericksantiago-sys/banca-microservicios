package com.banca.cuenta.domain.exception;

/** El numero de cuenta ya esta registrado. */
public final class CuentaDuplicadaException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public CuentaDuplicadaException() {
        super("CUENTA_DUPLICADA", "Ya existe una cuenta con ese numero");
    }
}
