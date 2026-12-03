package com.banca.cuenta.domain.model;

/** Tipo de movimiento, derivado siempre del signo del valor. */
public enum TipoMovimiento {
    /** Credito: valor positivo. */
    DEPOSITO("Deposito"),
    /** Debito: valor negativo. */
    RETIRO("Retiro");

    private final String etiqueta;

    TipoMovimiento(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /**
     * Nombre para mostrar.
     *
     * @return etiqueta
     */
    public String etiqueta() {
        return etiqueta;
    }

    /**
     * Deriva el tipo del signo del valor.
     *
     * @param valor valor del movimiento (distinto de cero)
     * @return {@link #DEPOSITO} si es positivo, {@link #RETIRO} si es negativo
     */
    public static TipoMovimiento de(Dinero valor) {
        return valor.esPositivo() ? DEPOSITO : RETIRO;
    }
}
