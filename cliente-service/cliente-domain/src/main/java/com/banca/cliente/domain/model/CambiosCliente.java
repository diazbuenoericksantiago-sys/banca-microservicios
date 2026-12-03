package com.banca.cliente.domain.model;

/**
 * Cambios a aplicar sobre un cliente. Los valores {@code null} significan "sin cambio", lo que permite usar el mismo
 * tipo para reemplazos completos (PUT) y parciales (PATCH).
 *
 * @param nombre nombre nuevo
 * @param genero genero nuevo
 * @param edad edad nueva
 * @param direccion direccion nueva
 * @param telefono telefono nuevo
 * @param estado estado nuevo
 * @param hashContrasena hash de la contrasena nueva
 */
public record CambiosCliente(
        String nombre,
        Genero genero,
        Integer edad,
        String direccion,
        Telefono telefono,
        Boolean estado,
        String hashContrasena) {

    /**
     * Indica si solo cambian datos que el propio cliente puede modificar (contacto y contrasena).
     *
     * @return {@code true} si no cambian nombre, genero, edad ni estado
     */
    public boolean soloDatosDeContacto() {
        return nombre == null && genero == null && edad == null && estado == null;
    }

    @Override
    public String toString() {
        return "CambiosCliente[contrasena=" + (hashContrasena == null ? "sin cambio" : "****") + "]";
    }
}
