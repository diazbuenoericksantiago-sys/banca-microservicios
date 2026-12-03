package com.banca.cuenta;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del microservicio de Cuentas y Movimientos.
 *
 * <p>Este modulo solo ensambla la aplicacion: los casos de uso viven en {@code cuenta-application} y los
 * adaptadores en {@code cuenta-infrastructure}.
 */
@SpringBootApplication
public class CuentaServiceApplication {

    /**
     * Arranca la aplicacion Spring Boot.
     *
     * @param args argumentos de linea de comandos
     */
    public static void main(String[] args) {
        SpringApplication.run(CuentaServiceApplication.class, args);
    }
}
