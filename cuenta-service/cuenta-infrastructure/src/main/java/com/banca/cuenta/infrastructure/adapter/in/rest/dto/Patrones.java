package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

/** Expresiones de validacion por lista blanca compartidas por los DTO (anti-inyeccion). */
public final class Patrones {

    /** Numero de cuenta: solo digitos. */
    public static final String NUMERO_CUENTA = "^\\d{6,20}$";

    /** Tipo de cuenta, sin distinguir mayusculas. */
    public static final String TIPO_CUENTA = "^(?i)(ahorros|corriente)$";

    /** UUID canonico. */
    public static final String UUID = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    /** Descripcion libre de un movimiento. */
    public static final String DESCRIPCION = "^[\\p{L}\\p{N}][\\p{L}\\p{N} .,#°º/:()-]{0,199}$";

    /** Mensaje para formatos invalidos (no refleja el valor recibido). */
    public static final String FORMATO_INVALIDO = "tiene un formato invalido";

    private Patrones() {}
}
