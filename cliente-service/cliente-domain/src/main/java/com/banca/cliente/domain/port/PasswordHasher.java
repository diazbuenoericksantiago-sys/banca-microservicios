package com.banca.cliente.domain.port;

/** Algoritmo de hash de contrasenas (puerto del dominio; la implementacion vive en infraestructura). */
public interface PasswordHasher {

    /**
     * Calcula el hash de una contrasena.
     *
     * @param contrasena contrasena en claro
     * @return hash con sal, listo para almacenar
     */
    String hash(String contrasena);

    /**
     * Compara una contrasena en claro con un hash almacenado, en tiempo constante.
     *
     * @param contrasena contrasena en claro
     * @param hash hash almacenado
     * @return {@code true} si coinciden
     */
    boolean coincide(String contrasena, String hash);
}
