package com.banca.cliente;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del microservicio de Clientes.
 *
 * <p>Este modulo solo ensambla la aplicacion: los casos de uso viven en {@code cliente-application} y los
 * adaptadores en {@code cliente-infrastructure}.
 */
@SpringBootApplication
public class ClienteServiceApplication {

    /**
     * Arranca la aplicacion Spring Boot.
     *
     * @param args argumentos de linea de comandos
     */
    public static void main(String[] args) {
        SpringApplication.run(ClienteServiceApplication.class, args);
    }
}
