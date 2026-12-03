package com.banca.cliente.it;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base de las pruebas de integracion: la aplicacion completa sobre un puerto real, con PostgreSQL y Kafka en
 * contenedores. Todas las subclases comparten el mismo contexto (y los mismos contenedores).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(Contenedores.class)
abstract class IntegracionBase {

    static final String ADMIN = "admin.it";
    static final String CLAVE_ADMIN = "Clave-" + UUID.randomUUID();
    static final String TOPICO = "clientes.v1.eventos";

    @LocalServerPort
    int puerto;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("banca.chassis.security.jwt-public-key", LlavesDePrueba::publica);
        registro.add("banca.cliente.jwt.private-key", LlavesDePrueba::privada);
        registro.add("banca.cliente.admin.usuario", () -> ADMIN);
        registro.add("banca.cliente.admin.contrasena", () -> CLAVE_ADMIN);
        registro.add("banca.cliente.outbox.intervalo", () -> "PT0.2S");
    }

    /** Identificacion de 10 digitos unica por prueba, para que las ejecuciones sean independientes. */
    static String identificacionNueva() {
        return String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L));
    }
}
