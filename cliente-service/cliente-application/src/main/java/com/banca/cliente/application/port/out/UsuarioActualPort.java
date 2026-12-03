package com.banca.cliente.application.port.out;

/** Usuario autenticado que ejecuta el caso de uso. */
public interface UsuarioActualPort {

    /**
     * Identificador del usuario (claim {@code sub} del token).
     *
     * @return clienteId para clientes o id interno para operadores
     */
    String sujeto();

    /**
     * Indica si el usuario es un operador administrador.
     *
     * @return {@code true} si tiene rol ADMIN
     */
    boolean esAdmin();
}
