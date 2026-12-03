package com.banca.cuenta.domain.exception;

/** El movimiento no existe o no pertenece al usuario autenticado. */
public final class MovimientoNoEncontradoException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public MovimientoNoEncontradoException() {
        super("MOVIMIENTO_NO_ENCONTRADO", "El movimiento no existe");
    }
}
