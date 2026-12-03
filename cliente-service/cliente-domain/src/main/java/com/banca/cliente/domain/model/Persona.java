package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.Objects;

/**
 * Persona natural. Clase base de {@link Cliente}, tal como lo pide el modelo del enunciado.
 *
 * <p>La identificacion es inmutable: identifica a la persona y no se corrige con una actualizacion.
 */
public abstract class Persona {

    private String nombre;
    private Genero genero;
    private int edad;
    private final Identificacion identificacion;
    private String direccion;
    private Telefono telefono;

    /**
     * Crea la persona con datos ya validados.
     *
     * @param datos datos personales
     */
    protected Persona(DatosPersona datos) {
        Objects.requireNonNull(datos, "datos");
        this.identificacion = datos.identificacion();
        asignar(datos);
    }

    /**
     * Reemplaza los datos personales conservando la identificacion.
     *
     * @param datos datos nuevos
     * @throws DatoInvalidoException si se intenta cambiar la identificacion
     */
    protected final void reemplazarDatos(DatosPersona datos) {
        if (!identificacion.equals(datos.identificacion())) {
            throw new DatoInvalidoException("identificacion", "No se puede modificar");
        }
        asignar(datos);
    }

    private void asignar(DatosPersona datos) {
        this.nombre = datos.nombre();
        this.genero = datos.genero();
        this.edad = datos.edad();
        this.direccion = datos.direccion();
        this.telefono = datos.telefono();
    }

    /**
     * Datos personales actuales.
     *
     * @return copia inmutable de los datos
     */
    public DatosPersona datosPersona() {
        return new DatosPersona(nombre, genero, edad, identificacion, direccion, telefono);
    }

    /**
     * Nombre completo.
     *
     * @return nombre
     */
    public String getNombre() {
        return nombre;
    }

    /**
     * Genero declarado.
     *
     * @return genero
     */
    public Genero getGenero() {
        return genero;
    }

    /**
     * Edad.
     *
     * @return edad en años
     */
    public int getEdad() {
        return edad;
    }

    /**
     * Identificacion.
     *
     * @return cedula o RUC
     */
    public Identificacion getIdentificacion() {
        return identificacion;
    }

    /**
     * Direccion.
     *
     * @return direccion
     */
    public String getDireccion() {
        return direccion;
    }

    /**
     * Telefono.
     *
     * @return telefono de contacto
     */
    public Telefono getTelefono() {
        return telefono;
    }
}
