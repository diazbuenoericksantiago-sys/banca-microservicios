package com.banca.cliente.domain.exception;

/**
 * El cliente no existe, fue eliminado o pertenece a otra persona.
 *
 * <p>Los tres casos responden igual para no revelar la existencia de recursos ajenos (IDOR / BOLA).
 */
public final class ClienteNoEncontradoException extends ClienteDomainException {

    private static final long serialVersionUID = 1L;

    /** Crea el error. */
    public ClienteNoEncontradoException() {
        super("CLIENTE_NO_ENCONTRADO", "El cliente no existe");
    }
}
