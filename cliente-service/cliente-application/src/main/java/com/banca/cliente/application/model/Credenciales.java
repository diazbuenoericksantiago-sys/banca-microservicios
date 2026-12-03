package com.banca.cliente.application.model;

/**
 * Credenciales recibidas para autenticarse.
 *
 * @param usuario identificacion del cliente o usuario del operador
 * @param contrasena contrasena en claro (nunca se registra ni se imprime)
 */
public record Credenciales(String usuario, String contrasena) {

    @Override
    public String toString() {
        return "Credenciales[usuario=****, contrasena=****]";
    }
}
