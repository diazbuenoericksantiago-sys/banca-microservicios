package com.banca.cuenta.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.banca.cuenta.it.ApiDePrueba.Respuesta;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;

/** F6: prueba de integracion de cuenta-service con PostgreSQL y Kafka reales. */
@DisplayName("cuenta-service de punta a punta")
class CuentaApiIT extends IntegracionBase {

    private static final String CUENTAS = "/api/cuentas";
    private static final String MOVIMIENTOS = "/api/movimientos";
    private static final ZoneId GUAYAQUIL = ZoneId.of("America/Guayaquil");

    @Autowired
    private KafkaContainer kafkaContainer;

    @Autowired
    private PlatformTransactionManager transacciones;

    private ApiDePrueba api;
    private String admin;

    @BeforeEach
    void setUp() {
        api = new ApiDePrueba(puerto);
        admin = Tokens.admin();
    }

    private String abrirCuenta(String clienteId, String tipo, String saldoInicial) {
        String numero = numeroNuevo();
        Respuesta alta = api.post(
                CUENTAS,
                admin,
                Map.of(
                        "numeroCuenta", numero,
                        "tipo", tipo,
                        "saldoInicial", new BigDecimal(saldoInicial),
                        "clienteId", clienteId));
        assertThat(alta.status()).as(alta.texto()).isEqualTo(201);
        return numero;
    }

    private BigDecimal saldo(String numero) {
        return jdbc.queryForObject(
                "SELECT saldo_disponible FROM cuenta WHERE numero_cuenta = ?", BigDecimal.class, numero);
    }

    @Test
    @DisplayName("F1-F3: abre una cuenta, registra depositos y retiros y rechaza el retiro sin saldo")
    void cicloDeVidaDeUnaCuentaConSusMovimientos() {
        String jose = clienteSincronizado("Jose Lema");
        String tokenJose = Tokens.cliente(jose);
        String numero = abrirCuenta(jose, "Ahorros", "2000");

        Respuesta consulta = api.get(CUENTAS + "/" + numero, tokenJose);
        assertThat(consulta.status()).isEqualTo(200);
        assertThat(consulta.etag()).isEqualTo("\"0\"");
        assertThat(consulta.json().get("tipo").asString()).isEqualTo("Ahorros");

        Respuesta retiro = api.movimiento(tokenJose, numero, "-575");
        assertThat(retiro.status()).as(retiro.texto()).isEqualTo(201);
        assertThat(retiro.json().get("tipo").asString()).isEqualTo("RETIRO");
        assertThat(retiro.json().get("saldo").decimalValue()).isEqualByComparingTo("1425");
        assertThat(retiro.json().get("descripcion").asString()).isEqualTo("Retiro de 575");
        assertThat(retiro.cabeceras().getLocation())
                .hasToString(
                        MOVIMIENTOS + "/" + retiro.json().get("movimientoId").asString());

        Respuesta deposito = api.movimiento(tokenJose, numero, "600.50");
        assertThat(deposito.json().get("saldo").decimalValue()).isEqualByComparingTo("2025.50");

        Respuesta sinSaldo = api.movimiento(tokenJose, numero, "-2025.51");
        assertThat(sinSaldo.status()).isEqualTo(422);
        assertThat(sinSaldo.codigo()).isEqualTo("SALDO_NO_DISPONIBLE");
        assertThat(sinSaldo.json().get("detail").asString()).isEqualTo("Saldo no disponible");
        assertThat(saldo(numero)).isEqualByComparingTo("2025.50");

        Respuesta todo = api.movimiento(tokenJose, numero, "-2025.50");
        assertThat(todo.json().get("saldo").decimalValue()).isEqualByComparingTo("0");

        Respuesta listado = api.get(MOVIMIENTOS + "?numeroCuenta=" + numero, tokenJose);
        assertThat(listado.json().get("totalElementos").asLong()).isEqualTo(3);
        assertThat(listado.json().get("contenido").get(0).get("valor").decimalValue())
                .isEqualByComparingTo("-2025.50");
    }

    @Test
    @DisplayName("Idempotencia: un reintento no duplica el movimiento y reutilizar la clave con otro valor se rechaza")
    void losReintentosSonIdempotentes() {
        String cliente = clienteSincronizado("Marianela Montalvo");
        String token = Tokens.cliente(cliente);
        String numero = abrirCuenta(cliente, "Corriente", "100");
        UUID clave = UUID.randomUUID();

        Respuesta primero = api.movimiento(token, numero, "600", clave);
        Respuesta reintento = api.movimiento(token, numero, "600", clave);
        Respuesta otroValor = api.movimiento(token, numero, "601", clave);

        assertThat(primero.status()).isEqualTo(201);
        assertThat(primero.cabeceras().getFirst("Idempotent-Replayed")).isNull();
        assertThat(reintento.status()).isEqualTo(201);
        assertThat(reintento.cabeceras().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(reintento.json().get("movimientoId"))
                .isEqualTo(primero.json().get("movimientoId"));
        assertThat(otroValor.status()).isEqualTo(422);
        assertThat(otroValor.codigo()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        assertThat(saldo(numero)).isEqualByComparingTo("700");

        Respuesta otroUsuario = api.movimiento(admin, numero, "600", clave);
        assertThat(otroUsuario.status()).as("la clave es por usuario").isEqualTo(201);
        assertThat(saldo(numero)).isEqualByComparingTo("1300");

        Respuesta sinClave = api.llamar(
                HttpMethod.POST, MOVIMIENTOS, token, "{\"numeroCuenta\":\"" + numero + "\",\"valor\":1}", Map.of());
        assertThat(sinClave.status()).isEqualTo(400);
    }

    @Test
    @DisplayName("Concurrencia: retiros simultaneos nunca dejan el saldo negativo")
    void losRetirosConcurrentesSeSerializan() throws Exception {
        String cliente = clienteSincronizado("Juan Osorio");
        String token = Tokens.cliente(cliente);
        String numero = abrirCuenta(cliente, "Ahorros", "1000");

        List<Future<Respuesta>> envios = new ArrayList<>();
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                envios.add(hilos.submit(() -> api.movimiento(token, numero, "-100")));
            }
        }
        List<Integer> estados = new ArrayList<>();
        for (Future<Respuesta> envio : envios) {
            estados.add(envio.get().status());
        }

        assertThat(estados).filteredOn(s -> s == 201).hasSize(10);
        assertThat(estados).filteredOn(s -> s == 422).hasSize(10);
        assertThat(saldo(numero)).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM movimiento m JOIN cuenta c ON c.id = m.cuenta_id "
                                + "WHERE c.numero_cuenta = ? AND m.saldo < 0",
                        Integer.class,
                        numero))
                .isZero();
    }

    @Test
    @DisplayName("IDOR: un cliente no ve ni opera recursos de otro (404, sin revelar que existen)")
    void unClienteNoAccedeARecursosAjenos() {
        String duena = clienteSincronizado("Marianela Montalvo");
        String intruso = clienteSincronizado("Intruso");
        String tokenIntruso = Tokens.cliente(intruso);
        String numero = abrirCuenta(duena, "Ahorros", "500");
        String movimientoId = api.movimiento(Tokens.cliente(duena), numero, "-100")
                .json()
                .get("movimientoId")
                .asString();

        assertThat(api.get(CUENTAS + "/" + numero, tokenIntruso).status()).isEqualTo(404);
        assertThat(api.movimiento(tokenIntruso, numero, "-100").status()).isEqualTo(404);
        assertThat(api.get(MOVIMIENTOS + "/" + movimientoId, tokenIntruso).status())
                .isEqualTo(404);
        assertThat(api.get(MOVIMIENTOS + "?numeroCuenta=" + numero, tokenIntruso)
                        .status())
                .isEqualTo(404);
        assertThat(api.get(MOVIMIENTOS, tokenIntruso)
                        .json()
                        .get("totalElementos")
                        .asLong())
                .isZero();
        assertThat(api.get(CUENTAS + "?clienteId=" + duena, tokenIntruso)
                        .json()
                        .get("totalElementos")
                        .asLong())
                .isZero();
        assertThat(api.get("/api/reportes?fecha=2022-02-01,2022-02-10&cliente=" + duena, tokenIntruso)
                        .status())
                .isEqualTo(404);
        assertThat(saldo(numero)).isEqualByComparingTo("400");
        Map<String, Object> altaValida =
                Map.of("numeroCuenta", numeroNuevo(), "tipo", "Ahorros", "saldoInicial", 1, "clienteId", intruso);
        assertThat(api.post(CUENTAS, tokenIntruso, altaValida).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Reverso: compensa el movimiento una sola vez")
    void unMovimientoSeRevierteUnaSolaVez() {
        String cliente = clienteSincronizado("Jose Lema");
        String numero = abrirCuenta(cliente, "Corriente", "1000");
        String retiroId =
                api.movimiento(admin, numero, "-250").json().get("movimientoId").asString();

        Respuesta reverso = api.post(MOVIMIENTOS + "/" + retiroId + "/reverso", admin, null);
        Respuesta otraVez = api.post(MOVIMIENTOS + "/" + retiroId + "/reverso", admin, null);
        Respuesta delCliente = api.post(MOVIMIENTOS + "/" + retiroId + "/reverso", Tokens.cliente(cliente), null);

        assertThat(reverso.status()).as(reverso.texto()).isEqualTo(201);
        assertThat(reverso.json().get("valor").decimalValue()).isEqualByComparingTo("250");
        assertThat(reverso.json().get("reversoDe").asString()).isEqualTo(retiroId);
        assertThat(otraVez.status()).isEqualTo(409);
        assertThat(otraVez.codigo()).isEqualTo("MOVIMIENTO_YA_REVERTIDO");
        assertThat(delCliente.status()).isEqualTo(403);
        assertThat(saldo(numero)).isEqualByComparingTo("1000");

        Respuesta descripcion = api.llamar(
                HttpMethod.PATCH,
                MOVIMIENTOS + "/" + retiroId,
                admin,
                Map.of("descripcion", "Retiro en ventanilla"),
                Map.of());
        assertThat(descripcion.status()).isEqualTo(200);
        assertThat(descripcion.json().get("valor").decimalValue()).isEqualByComparingTo("-250");
    }

    @Test
    @DisplayName("Cuentas: el administrador actualiza con If-Match y una version vieja se rechaza")
    void actualizacionConControlDeConcurrencia() {
        String cliente = clienteSincronizado("Jose Lema");
        String numero = abrirCuenta(cliente, "Ahorros", "10");

        Respuesta cambio = api.llamar(
                HttpMethod.PUT,
                CUENTAS + "/" + numero,
                admin,
                Map.of("tipo", "Corriente", "estado", true),
                Map.of("If-Match", "\"0\""));
        Respuesta vieja = api.llamar(
                HttpMethod.PATCH, CUENTAS + "/" + numero, admin, Map.of("estado", false), Map.of("If-Match", "\"0\""));

        assertThat(cambio.status()).isEqualTo(200);
        assertThat(cambio.etag()).isEqualTo("\"1\"");
        assertThat(cambio.json().get("tipo").asString()).isEqualTo("Corriente");
        assertThat(cambio.json().get("saldoInicial").decimalValue()).isEqualByComparingTo("10");
        assertThat(vieja.status()).isEqualTo(412);
        assertThat(api.post(
                                CUENTAS,
                                admin,
                                Map.of(
                                        "numeroCuenta",
                                        numero,
                                        "tipo",
                                        "Ahorros",
                                        "saldoInicial",
                                        1,
                                        "clienteId",
                                        cliente))
                        .status())
                .isEqualTo(409);
    }

    @Test
    @DisplayName("Consistencia eventual: sin el evento del cliente no se abren cuentas")
    void noSeAbrenCuentasDeClientesDesconocidos() {
        Respuesta alta = api.post(
                CUENTAS,
                admin,
                Map.of(
                        "numeroCuenta",
                        numeroNuevo(),
                        "tipo",
                        "Ahorros",
                        "saldoInicial",
                        1,
                        "clienteId",
                        UUID.randomUUID().toString()));

        assertThat(alta.status()).isEqualTo(422);
        assertThat(alta.codigo()).isEqualTo("CLIENTE_NO_DISPONIBLE");
    }

    @Test
    @DisplayName("Eventos: eliminar un cliente inactiva sus cuentas; un evento atrasado no revierte el estado")
    void laEliminacionDelClienteInactivaSusCuentas() {
        String cliente = clienteSincronizado("Cliente Por Eliminar");
        String numero = abrirCuenta(cliente, "Ahorros", "100");

        publicarEvento(TIPO_ACTUALIZADO, cliente, "Cliente Renombrado", true, 1);
        publicarEvento(TIPO_ELIMINADO, cliente, "Cliente Renombrado", false, 2);
        esperarVersion(cliente, 2);
        UUID atrasado = publicarEvento(TIPO_ACTUALIZADO, cliente, "Version Vieja", true, 1);
        await().atMost(Duration.ofSeconds(30))
                .until(() -> jdbc.queryForObject(
                                "SELECT COUNT(*) FROM evento_procesado WHERE evento_id = ?", Integer.class, atrasado)
                        == 1);

        assertThat(jdbc.queryForMap(
                        "SELECT nombre, eliminado, version_cliente FROM cliente_snapshot WHERE cliente_id = ?::uuid",
                        cliente))
                .containsEntry("nombre", "Cliente Renombrado")
                .containsEntry("eliminado", true)
                .containsEntry("version_cliente", 2L);
        Respuesta cuenta = api.get(CUENTAS + "/" + numero, admin);
        assertThat(cuenta.json().get("estado").asBoolean()).isFalse();
        Respuesta movimiento = api.movimiento(admin, numero, "10");
        assertThat(movimiento.status()).isEqualTo(422);
        assertThat(movimiento.codigo()).isEqualTo("CUENTA_INACTIVA");
    }

    @Test
    @DisplayName("Eventos: un evento mal formado va a la DLT sin bloquear a los siguientes")
    void losEventosMalFormadosVanALaDlt() {
        String clave = "dlt-" + UUID.randomUUID();
        publicarCrudo(clave, "{\"specversion\":\"1.0\",\"id\":\"no-es-uuid\"}");
        String siguiente = clienteSincronizado("Cliente Posterior");

        Properties config = new Properties();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaContainer.getBootstrapServers());
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "it-dlt-" + UUID.randomUUID());
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (KafkaConsumer<String, String> dlt =
                new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            dlt.subscribe(List.of(TOPICO + ".DLT"));
            List<ConsumerRecord<String, String>> recibidos = new ArrayList<>();
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                dlt.poll(Duration.ofMillis(500)).forEach(recibidos::add);
                return recibidos.stream().anyMatch(r -> clave.equals(r.key()));
            });
            ConsumerRecord<String, String> muerto = recibidos.stream()
                    .filter(r -> clave.equals(r.key()))
                    .findFirst()
                    .orElseThrow();
            assertThat(muerto.headers().lastHeader("kafka_dlt-exception-fqcn")).isNotNull();
        }
        assertThat(siguiente).isNotBlank();
    }

    @Test
    @DisplayName("F4: estado de cuenta del periodo con saldos y movimientos")
    void reporteDeEstadoDeCuenta() {
        String cliente = clienteSincronizado("Marianela Montalvo");
        String token = Tokens.cliente(cliente);
        String ahorros = abrirCuenta(cliente, "Ahorros", "540");
        String corriente = abrirCuenta(cliente, "Corriente", "100");
        abrirCuenta(cliente, "Ahorros", "0");
        api.movimiento(token, ahorros, "-540");
        api.movimiento(token, corriente, "600");
        LocalDate hoy = LocalDate.now(GUAYAQUIL);
        String rango = hoy.minusDays(1) + "," + hoy.plusDays(1);

        Respuesta anidado = api.get("/api/reportes?fecha=" + rango + "&cliente=" + cliente, token);
        Respuesta plano = api.get("/api/reportes?fecha=" + rango + "&cliente=" + cliente + "&formato=plano", admin);
        Respuesta pasado = api.get("/api/reportes?fecha=2022-02-01,2022-02-10&cliente=" + cliente, token);

        assertThat(anidado.status()).as(anidado.texto()).isEqualTo(200);
        assertThat(anidado.json().get("cliente").asString()).isEqualTo("Marianela Montalvo");
        assertThat(anidado.json().get("cuentas")).hasSize(3);
        assertThat(plano.status()).isEqualTo(200);
        assertThat(plano.json()).hasSize(2);
        assertThat(plano.json().get(0).get("numeroCuenta").asString()).isEqualTo(corriente);
        assertThat(plano.json().get(0).get("saldoDisponible").decimalValue()).isEqualByComparingTo("700");
        assertThat(plano.json().get(1).get("movimiento").decimalValue()).isEqualByComparingTo("-540");
        assertThat(plano.json().get(1).get("fecha").asString()).isEqualTo(hoy.toString());
        assertThat(pasado.json().get("cuentas")).hasSize(3);
        assertThat(pasado.json().get("cuentas").get(0).get("movimientos")).isEmpty();
        assertThat(api.get("/api/reportes?fecha=2022-01-01,2023-12-31&cliente=" + cliente, token)
                        .status())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("Pools: las transacciones de solo lectura usan el pool lector")
    void lasLecturasVanAlPoolLector() {
        TransactionTemplate lectura = new TransactionTemplate(transacciones);
        lectura.setReadOnly(true);
        TransactionTemplate escritura = new TransactionTemplate(transacciones);

        String lector = lectura.execute(
                estado -> jdbc.queryForObject("SELECT current_setting('application_name')", String.class));
        String escritor = escritura.execute(
                estado -> jdbc.queryForObject("SELECT current_setting('application_name')", String.class));

        assertThat(lector).isEqualTo("cuenta-reader");
        assertThat(escritor).isEqualTo("cuenta-writer");
    }

    static Stream<Arguments> payloadsMaliciosos() {
        String titular = "\"clienteId\":\"6f1c2a9e-4b7d-4c1e-9a1f-3e2d1c0b9a87\"";
        return Stream.of(
                Arguments.of(
                        "{\"numeroCuenta\":\"478758'; DROP TABLE cuenta; --\",\"tipo\":\"Ahorros\",\"saldoInicial\":1,"
                                + titular + "}",
                        "VALIDACION"),
                Arguments.of(
                        "{\"numeroCuenta\":\"4787580\",\"tipo\":\"Ahorros' OR '1'='1\",\"saldoInicial\":1," + titular
                                + "}",
                        "VALIDACION"),
                Arguments.of(
                        "{\"numeroCuenta\":\"4787580\",\"tipo\":\"Ahorros\",\"saldoInicial\":1," + titular
                                + ",\"saldoDisponible\":999999}",
                        "SOLICITUD_INVALIDA"));
    }

    @ParameterizedTest
    @MethodSource("payloadsMaliciosos")
    @DisplayName("Anti-inyeccion: los payloads maliciosos se rechazan sin efecto en la base")
    void losPayloadsMaliciososSeRechazan(String cuerpo, String codigo) {
        Integer antes = jdbc.queryForObject("SELECT COUNT(*) FROM cuenta", Integer.class);

        Respuesta respuesta = api.post(CUENTAS, admin, cuerpo);

        assertThat(respuesta.status()).isEqualTo(400);
        assertThat(respuesta.codigo()).isEqualTo(codigo);
        assertThat(respuesta.texto()).doesNotContain("DROP TABLE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cuenta", Integer.class))
                .isEqualTo(antes);
        assertThat(api.get(MOVIMIENTOS + "?sort=cuenta.clienteId", admin).status())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("Seguridad: sin token 401 con problem+json; las sondas son publicas")
    void sinTokenNoHayAcceso() {
        Respuesta sinToken = api.get(CUENTAS, null);
        Respuesta tokenInvalido = api.get(CUENTAS, "no.es.un.jwt");

        assertThat(sinToken.status()).isEqualTo(401);
        assertThat(sinToken.cabeceras().getContentType()).isNotNull();
        assertThat(sinToken.cabeceras().getContentType().isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .isTrue();
        assertThat(tokenInvalido.status()).isEqualTo(401);
        assertThat(api.get("/actuator/health/readiness", null)
                        .json()
                        .get("status")
                        .asString())
                .isEqualTo("UP");
    }
}
