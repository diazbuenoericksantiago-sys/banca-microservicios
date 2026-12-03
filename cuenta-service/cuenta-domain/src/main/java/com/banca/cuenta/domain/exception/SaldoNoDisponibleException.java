package com.banca.cuenta.domain.exception;

/** F3: el movimiento dejaria la cuenta con saldo negativo. */
public final class SaldoNoDisponibleException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public SaldoNoDisponibleException() {
        super("SALDO_NO_DISPONIBLE", "Saldo no disponible");
    }
}
