package com.banca.cliente.infrastructure.adapter.in.rest.dto;

/** Expresiones de lista blanca compartidas por los DTO (primera barrera; el dominio vuelve a validar). */
public final class Patrones {

    /** Nombre: letras, espacios, punto, apostrofo y guion. */
    public static final String NOMBRE = "^\\p{L}[\\p{L} .'-]{1,119}$";
    /** Direccion: letras, numeros, espacios y signos basicos. */
    public static final String DIRECCION = "^[\\p{L}\\p{N}][\\p{L}\\p{N} .,#°º/-]{2,199}$";
    /** Cedula (10 digitos) o RUC (13 digitos). */
    public static final String IDENTIFICACION = "^\\d{10}(\\d{3})?$";
    /** Telefono de 7 a 15 digitos con prefijo internacional opcional. */
    public static final String TELEFONO = "^\\+?\\d{7,15}$";
    /** Mensaje generico: no refleja el valor recibido. */
    public static final String FORMATO_INVALIDO = "tiene un formato invalido";

    private Patrones() {}
}
