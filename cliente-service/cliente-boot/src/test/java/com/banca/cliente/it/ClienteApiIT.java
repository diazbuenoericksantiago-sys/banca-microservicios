package com.banca.cliente.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.banca.cliente.it.ApiDePrueba.Respuesta;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** F6: prueba de integracion de cliente-service con PostgreSQL y Kafka reales. */
@DisplayName("cliente-service de punta a punta")
class ClienteApiIT extends IntegracionBase {

    private static final String CLIENTES = "/api/clientes";

    @Autowired
    private KafkaContainer kafka;

    @Autowired
    private JdbcTemplate jdbc;

    private ApiDePrueba api;
    private String tokenAdmin;
    private KafkaConsumer<String, String> consumidor;

    @BeforeEach
    void setUp() {
        api = new ApiDePrueba(puerto);
        tokenAdmin = api.token(ADMIN, CLAVE_ADMIN);
        Properties config = new Properties();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID());
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumidor = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer());
        consumidor.subscribe(List.of(TOPICO));
    }

    @AfterEach
    void cerrarConsumidor() {
        consumidor.close();
    }

    private static Map<String, Object> joseLema(String identificacion) {
        Map<String, Object> cliente = new LinkedHashMap<>();
        cliente.put("nombre", "Jose Lema");
        cliente.put("genero", "MASCULINO");
        cliente.put("edad", 35);
        cliente.put("identificacion", identificacion);
        cliente.put("direccion", "Otavalo sn y principal");
        cliente.put("telefono", "098254785");
        cliente.put("contrasena", "1234");
        return cliente;
    }

    private Respuesta crear(Map<String, Object> cliente) {
        Respuesta creado = api.post(CLIENTES, tokenAdmin, cliente);
        assertThat(creado.status()).as(creado.texto()).isEqualTo(201);
        return creado;
    }

    private List<JsonNode> eventosDe(String clienteId, int esperados) {
        JsonMapper json = JsonMapper.builder().build();
        List<JsonNode> eventos = new ArrayList<>();
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            for (ConsumerRecord<String, String> registro : consumidor.poll(Duration.ofMillis(300))) {
                if (clienteId.equals(registro.key())) {
                    assertThat(new String(
                                    registro.headers()
                                            .lastHeader("content-type")
                                            .value(),
                                    StandardCharsets.UTF_8))
                            .isEqualTo("application/cloudevents+json");
                    eventos.add(json.readTree(registro.value()));
                }
            }
            assertThat(eventos).hasSize(esperados);
        });
        return eventos;
    }

    @Test
    @DisplayName("crea, consulta, actualiza y elimina un cliente publicando sus eventos en Kafka")
    void cicloDeVidaCompletoConEventos() {
        String identificacion = identificacionNueva();
        Respuesta creado = crear(joseLema(identificacion));
        String clienteId = creado.json().get("clienteId").asString();
        assertThat(creado.cabeceras().getLocation()).hasToString(CLIENTES + "/" + clienteId);
        assertThat(creado.etag()).isEqualTo("\"0\"");
        assertThat(creado.json().get("identificacion").asString())
                .endsWith(identificacion.substring(6))
                .startsWith("*");
        assertThat(creado.texto()).doesNotContain(identificacion, "1234", "contrasena");

        Respuesta modificado = api.llamar(
                HttpMethod.PATCH,
                CLIENTES + "/" + clienteId,
                tokenAdmin,
                Map.of("direccion", "Amazonas y NNUU"),
                Map.of("If-Match", creado.etag()));
        assertThat(modificado.status()).as(modificado.texto()).isEqualTo(200);
        assertThat(modificado.etag()).isEqualTo("\"1\"");

        Respuesta eliminado = api.llamar(HttpMethod.DELETE, CLIENTES + "/" + clienteId, tokenAdmin, null, Map.of());
        assertThat(eliminado.status()).isEqualTo(204);
        assertThat(api.get(CLIENTES + "/" + clienteId, tokenAdmin).status()).isEqualTo(404);

        List<JsonNode> eventos = eventosDe(clienteId, 3);
        assertThat(eventos)
                .extracting(e -> e.get("type").asString())
                .containsExactly(
                        "com.banca.cliente.creado.v1",
                        "com.banca.cliente.actualizado.v1",
                        "com.banca.cliente.eliminado.v1");
        assertThat(eventos)
                .extracting(e -> e.get("data").get("version").asLong())
                .containsExactly(0L, 1L, 2L);
        assertThat(eventos.toString()).doesNotContain(identificacion, "098254785", "Otavalo");
    }

    @Test
    @DisplayName("un cliente solo accede a sus propios datos (IDOR -> 404)")
    void unClienteNoAccedeADatosAjenos() {
        String identificacion = identificacionNueva();
        String propio = crear(joseLema(identificacion)).json().get("clienteId").asString();
        String ajeno =
                crear(joseLema(identificacionNueva())).json().get("clienteId").asString();
        String tokenCliente = api.token(identificacion, "1234");

        Respuesta perfil = api.get(CLIENTES + "/me", tokenCliente);
        assertThat(perfil.status()).isEqualTo(200);
        assertThat(perfil.json().get("clienteId").asString()).isEqualTo(propio);
        assertThat(api.get(CLIENTES + "/" + propio, tokenCliente).status()).isEqualTo(200);
        assertThat(api.get(CLIENTES + "/" + ajeno, tokenCliente).status()).isEqualTo(404);
        assertThat(api.get(CLIENTES, tokenCliente).status()).isEqualTo(403);

        Respuesta cambioDeNombre = api.llamar(
                HttpMethod.PATCH, CLIENTES + "/" + propio, tokenCliente, Map.of("nombre", "Otro Nombre"), Map.of());
        assertThat(cambioDeNombre.status()).isEqualTo(403);
        Respuesta cambioDeTelefono = api.llamar(
                HttpMethod.PATCH, CLIENTES + "/" + propio, tokenCliente, Map.of("telefono", "0991112233"), Map.of());
        assertThat(cambioDeTelefono.status()).isEqualTo(200);
    }

    @Test
    @DisplayName("bloquea el acceso tras 5 intentos fallidos sin alterar la version del cliente")
    void bloqueoPorIntentosFallidos() {
        String identificacion = identificacionNueva();
        String clienteId =
                crear(joseLema(identificacion)).json().get("clienteId").asString();

        for (int intento = 0; intento < 5; intento++) {
            Respuesta fallido = api.post(
                    "/api/auth/token", null, Map.of("usuario", identificacion, "contrasena", "clave-incorrecta"));
            assertThat(fallido.status()).isEqualTo(401);
            assertThat(fallido.cabeceras().getFirst("WWW-Authenticate")).isEqualTo("Bearer");
        }
        Respuesta bloqueado =
                api.post("/api/auth/token", null, Map.of("usuario", identificacion, "contrasena", "1234"));

        assertThat(bloqueado.status()).isEqualTo(401);
        assertThat(api.get(CLIENTES + "/" + clienteId, tokenAdmin).etag()).isEqualTo("\"0\"");
    }

    @Test
    @DisplayName("dos actualizaciones con la misma version: la segunda recibe 412")
    void concurrenciaOptimista() {
        Respuesta creado = crear(joseLema(identificacionNueva()));
        String ruta = CLIENTES + "/" + creado.json().get("clienteId").asString();

        Respuesta primera =
                api.llamar(HttpMethod.PATCH, ruta, tokenAdmin, Map.of("edad", 36), Map.of("If-Match", creado.etag()));
        Respuesta segunda =
                api.llamar(HttpMethod.PATCH, ruta, tokenAdmin, Map.of("edad", 37), Map.of("If-Match", creado.etag()));

        assertThat(primera.status()).isEqualTo(200);
        assertThat(segunda.status()).isEqualTo(412);
        assertThat(segunda.json().get("code").asString()).isEqualTo("VERSION_DESACTUALIZADA");
    }

    @Test
    @DisplayName("una identificacion duplicada produce 409")
    void identificacionDuplicada() {
        String identificacion = identificacionNueva();
        crear(joseLema(identificacion));

        Respuesta duplicado = api.post(CLIENTES, tokenAdmin, joseLema(identificacion));

        assertThat(duplicado.status()).isEqualTo(409);
        assertThat(duplicado.texto()).doesNotContain("uk_persona", "persona_pkey", "SQL");
    }

    @ParameterizedTest(name = "rechaza {0}")
    @ValueSource(
            strings = {
                "Robert'); DROP TABLE persona;--",
                "Jose' OR '1'='1",
                "<script>alert(1)</script>",
                "Jose\r\nX-Inyectado: si"
            })
    @DisplayName("payloads de inyeccion en el nombre devuelven 400 y no alteran la base")
    void inyeccionEnElNombre(String malicioso) {
        Integer antes = jdbc.queryForObject("SELECT count(*) FROM persona", Integer.class);
        Map<String, Object> cliente = joseLema(identificacionNueva());
        cliente.put("nombre", malicioso);

        Respuesta respuesta = api.post(CLIENTES, tokenAdmin, cliente);

        assertThat(respuesta.status()).isEqualTo(400);
        assertThat(respuesta.json().get("code").asString()).isEqualTo("VALIDACION");
        assertThat(respuesta.texto()).doesNotContain(malicioso);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM persona", Integer.class))
                .isEqualTo(antes);
    }

    @Test
    @DisplayName("inyeccion en login, ordenamiento y asignacion masiva no tienen efecto")
    void otrosVectoresDeInyeccion() {
        assertThat(api.post("/api/auth/token", null, Map.of("usuario", "' OR 1=1 --", "contrasena", "x"))
                        .status())
                .isEqualTo(401);
        assertThat(api.get(CLIENTES + "?sort=nombre;DROP TABLE persona", tokenAdmin)
                        .status())
                .isEqualTo(400);
        Map<String, Object> conRol = joseLema(identificacionNueva());
        conRol.put("rol", "ADMIN");
        assertThat(api.post(CLIENTES, tokenAdmin, conRol).status()).isEqualTo(400);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM information_schema.tables WHERE table_name = 'persona'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("sin token o con token invalido responde 401 en formato RFC 9457")
    void sinAutenticacion() {
        Respuesta sinToken = api.get(CLIENTES, null);
        Respuesta tokenInvalido = api.get(CLIENTES, "no-es-un-jwt");

        assertThat(sinToken.status()).isEqualTo(401);
        assertThat(String.valueOf(sinToken.cabeceras().getContentType())).startsWith("application/problem+json");
        assertThat(tokenInvalido.status()).isEqualTo(401);
        assertThat(api.get("/actuator/health/readiness", null).status()).isEqualTo(200);
        assertThat(api.get("/api/seguridad/jwks", null).json().get("keys")).isNotEmpty();
    }
}
