package com.banca.platform.masking;

/**
 * Enmascaramiento de datos sensibles para respuestas y logs.
 *
 * <p>Conserva solo los ultimos caracteres necesarios para que una persona reconozca el dato (por ejemplo,
 * {@code ******5678}) sin exponerlo completo.
 */
public final class Enmascarador {

    private static final char MASCARA = '*';

    private Enmascarador() {}

    /**
     * Enmascara todo excepto los ultimos {@code visibles} caracteres.
     *
     * @param valor dato original (puede ser {@code null})
     * @param visibles cantidad de caracteres finales visibles
     * @return dato enmascarado, o {@code null} si el valor es {@code null}
     */
    public static String ultimos(String valor, int visibles) {
        if (valor == null) {
            return null;
        }
        int largo = valor.length();
        if (largo <= visibles) {
            return String.valueOf(MASCARA).repeat(largo);
        }
        return String.valueOf(MASCARA).repeat(largo - visibles) + valor.substring(largo - visibles);
    }
}
