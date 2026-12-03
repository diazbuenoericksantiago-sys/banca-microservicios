package com.banca.cuenta.it;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base de las pruebas de integracion: la aplicacion completa sobre un puerto real, con PostgreSQL y Kafka en
 * contenedores. Los clientes llegan como en produccion: eventos CloudEvents publicados en el topico de clientes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(Contenedores.class)
abstract class IntegracionBase {

    static final String TOPICO = "clientes.v1.eventos";
    static final String TIPO_CREADO = "com.banca.cliente.creado.v1";
    static final String TIPO_ACTUALIZADO = "com.banca.cliente.actualizado.v1";
    static final String TIPO_ELIMINADO = "com.banca.cliente.eliminado.v1";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int puerto;

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("banca.chassis.security.jwt-public-key", Tokens::llavePublica);
        registro.add("banca.cuenta.eventos.backoff-inicial", () -> "PT0.1S");
    }

    /** Numero de cuenta de 10 digitos unico por prueba, para que las ejecuciones sean independientes. */
    static String numeroNuevo() {
        return String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L));
    }

    /**
     * Publica un evento de cliente con el mismo formato que cliente-service.
     *
     * @return identificador del evento
     */
    UUID publicarEvento(String tipo, String clienteId, String nombre, boolean estado, long version) {
        UUID eventoId = UUID.randomUUID();
        publicarEvento(eventoId, tipo, clienteId, nombre, estado, version);
        return eventoId;
    }

    void publicarEvento(UUID eventoId, String tipo, String clienteId, String nombre, boolean estado, long version) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("clienteId", clienteId);
        datos.put("nombre", nombre);
        datos.put("estado", estado);
        datos.put("eliminado", TIPO_ELIMINADO.equals(tipo));
        datos.put("version", version);
        Map<String, Object> evento = new LinkedHashMap<>();
        evento.put("specversion", "1.0");
        evento.put("id", eventoId.toString());
        evento.put("type", tipo);
        evento.put("source", "/banca/cliente-service");
        evento.put("subject", clienteId);
        evento.put("time", Instant.now().toString());
        evento.put("datacontenttype", "application/json");
        evento.put("data", datos);
        publicarCrudo(clienteId, JSON.writeValueAsString(evento));
    }

    void publicarCrudo(String clave, String valor) {
        try {
            kafka.send(TOPICO, clave, valor).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo publicar el evento de prueba", e);
        }
    }

    /**
     * Registra un cliente activo y espera a que cuenta-service lo sincronice.
     *
     * @param nombre nombre del cliente
     * @return clienteId
     */
    String clienteSincronizado(String nombre) {
        String clienteId = UUID.randomUUID().toString();
        publicarEvento(TIPO_CREADO, clienteId, nombre, true, 0);
        esperarVersion(clienteId, 0);
        return clienteId;
    }

    void esperarVersion(String clienteId, long version) {
        await().atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(100))
                .until(() -> jdbc
                        .queryForList(
                                "SELECT version_cliente FROM cliente_snapshot WHERE cliente_id = ?::uuid",
                                Long.class,
                                clienteId)
                        .stream()
                        .anyMatch(v -> v >= version));
    }
}
