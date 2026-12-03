package com.banca.cuenta.domain.exception;

/** Se reutilizo una Idempotency-Key con un contenido diferente al original. */
public final class IdempotenciaConflictoException extends CuentaDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public IdempotenciaConflictoException() {
        super("IDEMPOTENCY_KEY_REUSED", "La Idempotency-Key ya se uso con una solicitud distinta");
    }
}
