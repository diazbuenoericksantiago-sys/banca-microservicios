package com.banca.cliente.domain.exception;

/** Un dato no cumple una invariante del dominio. El mensaje nunca incluye el valor recibido. */
public final class DatoInvalidoException extends ClienteDomainException {

    private static final long serialVersionUID = 1L;

    private final String campo;

    /**
     * Crea el error.
     *
     * @param campo nombre del campo invalido
     * @param mensaje regla incumplida
     */
    public DatoInvalidoException(String campo, String mensaje) {
        super("DATO_INVALIDO", mensaje);
        this.campo = campo;
    }

    /**
     * Campo que incumple la regla.
     *
     * @return nombre del campo
     */
    public String getCampo() {
        return campo;
    }
}
