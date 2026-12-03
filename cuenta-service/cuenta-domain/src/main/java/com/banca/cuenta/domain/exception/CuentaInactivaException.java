package com.banca.cuenta.domain.exception;

/** La cuenta esta inactiva y no admite movimientos. */
public final class CuentaInactivaException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public CuentaInactivaException() {
        super("CUENTA_INACTIVA", "La cuenta esta inactiva");
    }
}
