package com.banca.platform.error;

/**
 * Error tecnico de entrada detectado en la capa web (por ejemplo, un ordenamiento no permitido).
 *
 * <p>Se traduce a HTTP 400 con el codigo indicado. El mensaje no debe contener input del usuario.
 */
public class SolicitudInvalidaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;

    /**
     * Crea la excepcion.
     *
     * @param code codigo estable del error
     * @param message mensaje seguro para el cliente
     */
    public SolicitudInvalidaException(String code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * Devuelve el codigo estable del error.
     *
     * @return codigo del error
     */
    public String getCode() {
        return code;
    }
}
