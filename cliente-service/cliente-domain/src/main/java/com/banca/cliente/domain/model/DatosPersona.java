package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.regex.Pattern;

/**
 * Datos personales validados. Cada campo se valida con lista blanca, lo que tambien bloquea cargas de inyeccion.
 *
 * @param nombre nombre completo: letras, espacios, punto, apostrofo y guion
 * @param genero genero declarado
 * @param edad edad entre {@value #EDAD_MINIMA} y {@value #EDAD_MAXIMA} años
 * @param identificacion cedula o RUC
 * @param direccion direccion: letras, numeros, espacios y {@code . , # - / °}
 * @param telefono telefono de contacto
 */
public record DatosPersona(
        String nombre, Genero genero, int edad, Identificacion identificacion, String direccion, Telefono telefono) {

    /** Edad minima para ser cliente. */
    public static final int EDAD_MINIMA = 18;
    /** Edad maxima aceptada. */
    public static final int EDAD_MAXIMA = 120;

    private static final Pattern PATRON_NOMBRE = Pattern.compile("^\\p{L}[\\p{L} .'-]{1,119}$");
    private static final Pattern PATRON_DIRECCION = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} .,#°º/-]{2,199}$");

    /** Normaliza espacios y valida invariantes. */
    public DatosPersona {
        nombre = normalizar(nombre);
        direccion = normalizar(direccion);
        if (nombre == null || !PATRON_NOMBRE.matcher(nombre).matches()) {
            throw new DatoInvalidoException("nombre", "Debe tener entre 2 y 120 letras");
        }
        if (genero == null) {
            throw new DatoInvalidoException("genero", "Es obligatorio");
        }
        if (edad < EDAD_MINIMA || edad > EDAD_MAXIMA) {
            throw new DatoInvalidoException("edad", "Debe estar entre 18 y 120");
        }
        if (identificacion == null) {
            throw new DatoInvalidoException("identificacion", "Es obligatoria");
        }
        if (direccion == null || !PATRON_DIRECCION.matcher(direccion).matches()) {
            throw new DatoInvalidoException("direccion", "Debe tener entre 3 y 200 caracteres validos");
        }
        if (telefono == null) {
            throw new DatoInvalidoException("telefono", "Es obligatorio");
        }
    }

    private static String normalizar(String texto) {
        return texto == null ? null : texto.strip().replaceAll("\\s+", " ");
    }
}
