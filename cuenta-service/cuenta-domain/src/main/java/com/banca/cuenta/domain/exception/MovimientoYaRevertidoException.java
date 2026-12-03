package com.banca.cuenta.domain.exception;

/** Un movimiento solo admite un reverso. */
public final class MovimientoYaRevertidoException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public MovimientoYaRevertidoException() {
        super("MOVIMIENTO_YA_REVERTIDO", "El movimiento ya fue revertido");
    }
}
