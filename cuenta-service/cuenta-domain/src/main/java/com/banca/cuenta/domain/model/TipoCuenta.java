package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import java.util.Locale;

/** Tipos de cuenta. */
public enum TipoCuenta {
    /** Cuenta de ahorros. */
    AHORROS("Ahorros"),
    /** Cuenta corriente. */
    CORRIENTE("Corriente");

    private final String etiqueta;

    TipoCuenta(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /**
     * Nombre para mostrar, como en el enunciado ("Ahorros", "Corriente").
     *
     * @return etiqueta
     */
    public String etiqueta() {
        return etiqueta;
    }

    /**
     * Interpreta el tipo sin distinguir mayusculas ("Ahorros", "AHORROS", "ahorros").
     *
     * @param valor texto recibido
     * @return tipo de cuenta
     */
    public static TipoCuenta desde(String valor) {
        if (valor != null) {
            String normalizado = valor.strip().toUpperCase(Locale.ROOT);
            for (TipoCuenta tipo : values()) {
                if (tipo.name().equals(normalizado)) {
                    return tipo;
                }
            }
        }
        throw new DatoInvalidoException("tipo", "debe ser Ahorros o Corriente");
    }
}
