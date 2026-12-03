package com.banca.cliente.domain.exception;

/** El usuario autenticado intenta modificar datos que su rol no le permite (por ejemplo, su propio estado). */
public final class OperacionNoPermitidaException extends ClienteDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public OperacionNoPermitidaException() {
        super("OPERACION_NO_PERMITIDA", "Solo puede modificar su direccion, telefono y contrasena");
    }
}
