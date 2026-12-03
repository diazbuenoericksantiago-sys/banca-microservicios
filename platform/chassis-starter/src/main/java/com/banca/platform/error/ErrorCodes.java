package com.banca.platform.error;

/** Codigos de error tecnicos comunes a todos los servicios. */
public final class ErrorCodes {

    /** Error de validacion de entrada. */
    public static final String VALIDACION = "VALIDACION";
    /** Peticion malformada o ilegible. */
    public static final String SOLICITUD_INVALIDA = "SOLICITUD_INVALIDA";
    /** Recurso no encontrado o no visible para el usuario. */
    public static final String NO_ENCONTRADO = "NO_ENCONTRADO";
    /** Metodo HTTP no soportado. */
    public static final String METODO_NO_PERMITIDO = "METODO_NO_PERMITIDO";
    /** Tipo de contenido no soportado. */
    public static final String TIPO_CONTENIDO_NO_SOPORTADO = "TIPO_CONTENIDO_NO_SOPORTADO";
    /** Cuerpo de la peticion demasiado grande. */
    public static final String CARGA_DEMASIADO_GRANDE = "CARGA_DEMASIADO_GRANDE";
    /** Falta autenticacion o el token es invalido. */
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    /** El usuario no tiene permisos para la operacion. */
    public static final String ACCESO_DENEGADO = "ACCESO_DENEGADO";
    /** Payload JWE invalido o no descifrable. */
    public static final String JWE_INVALIDO = "JWE_INVALIDO";
    /** Error inesperado. */
    public static final String ERROR_INTERNO = "ERROR_INTERNO";

    private ErrorCodes() {}
}
