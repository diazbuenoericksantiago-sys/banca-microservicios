package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import java.util.regex.Pattern;

/**
 * Numero de cuenta: solo digitos, de 6 a 20. Su {@code toString} lo enmascara para que no llegue completo a los
 * logs.
 *
 * @param valor numero de cuenta
 */
public record NumeroCuenta(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^\\d{6,20}$");

    /** Valida el formato por lista blanca. */
    public NumeroCuenta {
        if (!esValido(valor)) {
            throw new DatoInvalidoException("numeroCuenta", "debe tener entre 6 y 20 digitos");
        }
    }

    /**
     * Indica si un texto tiene formato de numero de cuenta.
     *
     * @param valor texto a evaluar
     * @return {@code true} si es valido
     */
    public static boolean esValido(String valor) {
        return valor != null && FORMATO.matcher(valor).matches();
    }

    @Override
    public String toString() {
        return Mascara.ultimos(valor, 4);
    }
}
