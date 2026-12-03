package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.regex.Pattern;

/**
 * Identificacion de la persona: cedula (10 digitos) o RUC (13 digitos).
 *
 * <p>Se valida con lista blanca y su {@link #toString()} esta enmascarado.
 *
 * @param valor digitos de la identificacion
 */
public record Identificacion(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^\\d{10}(\\d{3})?$");

    /** Valida el formato. */
    public Identificacion {
        if (!esValida(valor)) {
            throw new DatoInvalidoException("identificacion", "Debe tener 10 (cedula) o 13 (RUC) digitos");
        }
    }

    /**
     * Indica si un texto tiene el formato de una identificacion, sin lanzar excepciones.
     *
     * @param valor texto a evaluar
     * @return {@code true} si es una cedula o RUC con formato valido
     */
    public static boolean esValida(String valor) {
        return valor != null && FORMATO.matcher(valor).matches();
    }

    @Override
    public String toString() {
        return Mascara.ultimos(valor, 4);
    }
}
