package com.banca.cliente.domain.exception;

/** La version enviada en {@code If-Match} no coincide con la actual: otro proceso modifico el cliente. */
public final class VersionDesactualizadaException extends ClienteDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public VersionDesactualizadaException() {
        super("VERSION_DESACTUALIZADA", "El cliente fue modificado por otro proceso. Consulte la version vigente");
    }
}
