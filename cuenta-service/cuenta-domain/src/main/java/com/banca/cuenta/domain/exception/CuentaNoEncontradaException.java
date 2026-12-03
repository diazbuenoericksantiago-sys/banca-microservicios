package com.banca.cuenta.domain.exception;

/** La cuenta no existe o no pertenece al usuario autenticado (no se distingue, para no revelar cuentas ajenas). */
public final class CuentaNoEncontradaException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public CuentaNoEncontradaException() {
        super("CUENTA_NO_ENCONTRADA", "La cuenta no existe");
    }
}
