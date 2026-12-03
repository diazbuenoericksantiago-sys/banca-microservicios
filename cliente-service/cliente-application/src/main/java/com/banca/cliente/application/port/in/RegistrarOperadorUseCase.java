package com.banca.cliente.application.port.in;

/** Alta del operador administrador inicial. */
public interface RegistrarOperadorUseCase {

    /**
     * Crea el operador si todavia no existe. Es idempotente: si ya existe no modifica nada.
     *
     * @param usuario nombre de usuario
     * @param contrasena contrasena en claro
     * @return {@code true} si se creo
     */
    boolean asegurarOperador(String usuario, String contrasena);
}
