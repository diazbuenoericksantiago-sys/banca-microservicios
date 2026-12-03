package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import java.util.regex.Pattern;

/** Validacion por lista blanca de las descripciones libres de los movimientos. */
public final class Descripcion {

    /** Longitud maxima. */
    public static final int MAXIMO = 200;

    private static final Pattern FORMATO = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} .,#°º/:()-]{0,199}$");

    private Descripcion() {}

    /**
     * Normaliza espacios y valida el texto.
     *
     * @param valor texto recibido; puede ser {@code null}
     * @return texto normalizado, o {@code null} si no se envio
     */
    public static String validar(String valor) {
        if (valor == null) {
            return null;
        }
        String normalizado = valor.strip().replaceAll("\\s+", " ");
        if (!FORMATO.matcher(normalizado).matches()) {
            throw new DatoInvalidoException("descripcion", "tiene un formato invalido");
        }
        return normalizado;
    }
}
