package com.banca.platform.crypto;

/** Error al procesar un payload JWE (formato, algoritmo no permitido o llave invalida). */
public class JweException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Crea la excepcion.
     *
     * @param message mensaje seguro para el cliente
     */
    public JweException(String message) {
        super(message);
    }

    /**
     * Crea la excepcion con su causa.
     *
     * @param message mensaje seguro para el cliente
     * @param cause causa original
     */
    public JweException(String message, Throwable cause) {
        super(message, cause);
    }
}
