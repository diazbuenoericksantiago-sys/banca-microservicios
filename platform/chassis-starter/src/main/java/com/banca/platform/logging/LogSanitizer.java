package com.banca.platform.logging;

/**
 * Neutraliza valores provenientes del usuario antes de incluirlos en un log.
 *
 * <p>Control anti-inyeccion de logs (CWE-117): reemplaza saltos de linea y tabulaciones para que un atacante no
 * pueda falsificar entradas, y acota la longitud para evitar inundar el sistema de logs.
 */
public final class LogSanitizer {

    /** Longitud maxima de un valor registrado. */
    public static final int MAX_LENGTH = 256;

    private LogSanitizer() {}

    /**
     * Devuelve una representacion segura del valor.
     *
     * @param value valor a registrar (puede ser {@code null})
     * @return texto sin caracteres de control y con longitud acotada
     */
    public static String limpiar(Object value) {
        if (value == null) {
            return "null";
        }
        String text = value.toString().replaceAll("[\\r\\n\\t]", "_");
        return text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) + "..." : text;
    }
}
