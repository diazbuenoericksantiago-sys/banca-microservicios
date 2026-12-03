package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.DatoInvalidoException;

/**
 * Politica de longitud de contrasenas.
 *
 * <p>El maximo de {@value #MAXIMO_BCRYPT} bytes evita el truncamiento silencioso de BCrypt. El minimo es
 * configurable: el enunciado usa claves de 4 digitos, por lo que el ambiente de la prueba lo fija en 4; en
 * produccion se recomienda 12 o mas (NIST SP 800-63B).
 *
 * @param minimo longitud minima
 */
public record PoliticaContrasena(int minimo) {

    /** Longitud maxima en bytes aceptada por BCrypt. */
    public static final int MAXIMO_BCRYPT = 72;

    /** Valida la politica. */
    public PoliticaContrasena {
        if (minimo < 1 || minimo > MAXIMO_BCRYPT) {
            throw new IllegalArgumentException("El minimo debe estar entre 1 y " + MAXIMO_BCRYPT);
        }
    }

    /**
     * Valida una contrasena en claro.
     *
     * @param contrasena contrasena recibida
     * @throws DatoInvalidoException si no cumple la politica
     */
    public void validar(String contrasena) {
        if (contrasena == null
                || contrasena.isBlank()
                || contrasena.length() < minimo
                || contrasena.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAXIMO_BCRYPT) {
            throw new DatoInvalidoException(
                    "contrasena", "Debe tener entre " + minimo + " y " + MAXIMO_BCRYPT + " caracteres");
        }
    }
}
