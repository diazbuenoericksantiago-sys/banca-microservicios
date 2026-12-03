package com.banca.cuenta.domain.exception;

/** El cliente no esta disponible para abrir cuentas (inexistente, inactivo, eliminado o aun no sincronizado). */
public final class ClienteNoDisponibleException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public ClienteNoDisponibleException() {
        super("CLIENTE_NO_DISPONIBLE", "El cliente no existe o esta inactivo");
    }
}
