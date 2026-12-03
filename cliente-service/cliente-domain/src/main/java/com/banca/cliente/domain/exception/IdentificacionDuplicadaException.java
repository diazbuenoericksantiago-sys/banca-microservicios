package com.banca.cliente.domain.exception;

/** Ya existe un cliente registrado con la misma identificacion. */
public final class IdentificacionDuplicadaException extends ClienteDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public IdentificacionDuplicadaException() {
        super("IDENTIFICACION_DUPLICADA", "Ya existe un cliente con la identificacion enviada");
    }
}
