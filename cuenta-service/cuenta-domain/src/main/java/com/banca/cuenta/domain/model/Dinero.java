package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Monto monetario con dos decimales exactos ({@code NUMERIC(19,2)} en la base). Nunca se redondea en silencio: un
 * valor con mas de dos decimales se rechaza.
 *
 * @param valor monto con escala 2; negativo para debitos
 */
public record Dinero(BigDecimal valor) implements Comparable<Dinero> {

    /** Decimales admitidos. */
    public static final int ESCALA = 2;

    private static final BigDecimal LIMITE = BigDecimal.TEN.pow(17);

    /** Monto cero. */
    public static final Dinero CERO = new Dinero(BigDecimal.ZERO);

    /** Normaliza la escala y valida los limites. */
    public Dinero {
        valor = normalizar("valor", valor);
    }

    /**
     * Crea un monto validandolo con el nombre del campo de origen.
     *
     * @param campo campo de origen, para el mensaje de error
     * @param valor monto
     * @return monto normalizado
     */
    public static Dinero de(String campo, BigDecimal valor) {
        return new Dinero(normalizar(campo, valor));
    }

    /**
     * Crea un monto a partir de su representacion textual.
     *
     * @param valor monto, por ejemplo {@code "-575.00"}
     * @return monto normalizado
     */
    public static Dinero de(String valor) {
        return new Dinero(new BigDecimal(valor));
    }

    private static BigDecimal normalizar(String campo, BigDecimal valor) {
        if (valor == null) {
            throw new DatoInvalidoException(campo, "es obligatorio");
        }
        if (valor.stripTrailingZeros().scale() > ESCALA) {
            throw new DatoInvalidoException(campo, "admite como maximo 2 decimales");
        }
        if (valor.abs().compareTo(LIMITE) >= 0) {
            throw new DatoInvalidoException(campo, "excede el monto maximo permitido");
        }
        return valor.setScale(ESCALA, RoundingMode.UNNECESSARY);
    }

    /**
     * Suma dos montos.
     *
     * @param otro monto a sumar
     * @return suma
     */
    public Dinero sumar(Dinero otro) {
        return new Dinero(valor.add(otro.valor));
    }

    /**
     * Monto con el signo invertido.
     *
     * @return monto negado
     */
    public Dinero negar() {
        return new Dinero(valor.negate());
    }

    /**
     * Valor absoluto.
     *
     * @return monto sin signo
     */
    public Dinero absoluto() {
        return new Dinero(valor.abs());
    }

    /**
     * Indica si es menor que cero.
     *
     * @return {@code true} si es negativo
     */
    public boolean esNegativo() {
        return valor.signum() < 0;
    }

    /**
     * Indica si es mayor que cero.
     *
     * @return {@code true} si es positivo
     */
    public boolean esPositivo() {
        return valor.signum() > 0;
    }

    /**
     * Indica si es cero.
     *
     * @return {@code true} si es cero
     */
    public boolean esCero() {
        return valor.signum() == 0;
    }

    @Override
    public int compareTo(Dinero otro) {
        return valor.compareTo(otro.valor);
    }

    /**
     * Representacion sin ceros decimales innecesarios, para textos como "Retiro de 575".
     *
     * @return monto legible
     */
    public String legible() {
        return valor.stripTrailingZeros().toPlainString();
    }

    @Override
    public String toString() {
        return valor.toPlainString();
    }
}
