package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.regex.Pattern;

/**
 * Telefono de contacto: de 7 a 15 digitos, con prefijo internacional {@code +} opcional.
 *
 * @param valor numero telefonico
 */
public record Telefono(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^\\+?\\d{7,15}$");

    /** Valida el formato. */
    public Telefono {
        if (valor == null || !FORMATO.matcher(valor).matches()) {
            throw new DatoInvalidoException("telefono", "Debe tener entre 7 y 15 digitos");
        }
    }

    @Override
    public String toString() {
        return Mascara.ultimos(valor, 3);
    }
}
