package com.banca.cuenta.domain.exception;

/** La version enviada en If-Match no coincide con la actual. */
public final class VersionDesactualizadaException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public VersionDesactualizadaException() {
        super("VERSION_DESACTUALIZADA", "La cuenta fue modificada por otra operacion");
    }
}
