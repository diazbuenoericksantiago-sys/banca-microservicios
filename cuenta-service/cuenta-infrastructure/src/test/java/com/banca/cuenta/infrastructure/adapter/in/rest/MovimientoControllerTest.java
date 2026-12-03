package com.banca.cuenta.infrastructure.adapter.in.rest;

import static com.banca.cuenta.infrastructure.TokensDePrueba.admin;
import static com.banca.cuenta.infrastructure.TokensDePrueba.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banca.cuenta.application.command.RegistrarMovimientoCommand;
import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.MovimientoRegistrado;
import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.in.ActualizarMovimientoUseCase;
import com.banca.cuenta.application.port.in.ConsultarMovimientoUseCase;
import com.banca.cuenta.application.port.in.RegistrarMovimientoUseCase;
import com.banca.cuenta.application.port.in.RevertirMovimientoUseCase;
import com.banca.cuenta.domain.exception.IdempotenciaConflictoException;
import com.banca.cuenta.domain.exception.SaldoNoDisponibleException;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import com.banca.cuenta.infrastructure.TokensDePrueba;
import com.banca.platform.config.ChassisSecurityAutoConfiguration;
import com.banca.platform.config.ChassisWebAutoConfiguration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = MovimientoController.class)
@ImportAutoConfiguration({ChassisWebAutoConfiguration.class, ChassisSecurityAutoConfiguration.class})
@Import(RestDePrueba.class)
class MovimientoControllerTest {

    private static final MovimientoId RETIRO_ID = MovimientoId.nuevo();
    private static final UUID CLAVE = UUID.randomUUID();
    private static final String RETIRO = "{\"numeroCuenta\":\"478758\",\"valor\":-575}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RegistrarMovimientoUseCase registrar;

    @MockitoBean
    private ConsultarMovimientoUseCase consultar;

    @MockitoBean
    private ActualizarMovimientoUseCase actualizar;

    @MockitoBean
    private RevertirMovimientoUseCase revertir;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("banca.chassis.security.jwt-public-key", TokensDePrueba::uriLlavePublica);
    }

    private static MovimientoResultado retiro(String descripcion, MovimientoId reversoDe) {
        return new MovimientoResultado(
                RETIRO_ID,
                new NumeroCuenta("478758"),
                Instant.parse("2022-02-10T15:00:00Z"),
                TipoMovimiento.RETIRO,
                Dinero.de("-575"),
                Dinero.de("1425"),
                descripcion,
                reversoDe);
    }

    private static MockHttpServletRequestBuilder con(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String cliente() {
        return token(UUID.randomUUID().toString(), "CLIENTE");
    }

    @Test
    void registraUnRetiroConClaveDeIdempotencia() throws Exception {
        when(registrar.registrar(any(), any()))
                .thenReturn(new MovimientoRegistrado(retiro("Retiro de 575", null), false));

        mvc.perform(con(post("/api/movimientos"), cliente())
                        .header(MovimientoController.IDEMPOTENCY_KEY, CLAVE.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RETIRO))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/movimientos/" + RETIRO_ID))
                .andExpect(header().doesNotExist(MovimientoController.IDEMPOTENT_REPLAYED))
                .andExpect(jsonPath("$.movimientoId").value(RETIRO_ID.toString()))
                .andExpect(jsonPath("$.tipo").value("RETIRO"))
                .andExpect(jsonPath("$.valor").value(-575.00))
                .andExpect(jsonPath("$.saldo").value(1425.00))
                .andExpect(jsonPath("$.descripcion").value("Retiro de 575"))
                .andExpect(jsonPath("$.fecha").value("2022-02-10T15:00:00Z"));

        ArgumentCaptor<RegistrarMovimientoCommand> comando = ArgumentCaptor.forClass(RegistrarMovimientoCommand.class);
        verify(registrar).registrar(comando.capture(), eq(CLAVE));
        assertThat(comando.getValue())
                .isEqualTo(new RegistrarMovimientoCommand(new NumeroCuenta("478758"), Dinero.de("-575"), null));
    }

    @Test
    void unReintentoDevuelveElMismoMovimientoMarcadoComoRepetido() throws Exception {
        when(registrar.registrar(any(), any())).thenReturn(new MovimientoRegistrado(retiro("Retiro", null), true));

        mvc.perform(con(post("/api/movimientos"), admin())
                        .header(MovimientoController.IDEMPOTENCY_KEY, CLAVE.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RETIRO))
                .andExpect(status().isCreated())
                .andExpect(header().string(MovimientoController.IDEMPOTENT_REPLAYED, "true"));
    }

    @Test
    void sinSaldoSeResponde422ConElMensajeDelEnunciado() throws Exception {
        when(registrar.registrar(any(), any())).thenThrow(new SaldoNoDisponibleException());

        mvc.perform(con(post("/api/movimientos"), admin())
                        .header(MovimientoController.IDEMPOTENCY_KEY, CLAVE.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroCuenta\":\"496825\",\"valor\":-541}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("SALDO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.detail").value("Saldo no disponible"));
    }

    @Test
    void reutilizarLaClaveConOtroContenidoSeResponde422() throws Exception {
        when(registrar.registrar(any(), any())).thenThrow(new IdempotenciaConflictoException());

        mvc.perform(con(post("/api/movimientos"), admin())
                        .header(MovimientoController.IDEMPOTENCY_KEY, CLAVE.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RETIRO))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-es-uuid", "1' OR '1'='1"})
    void laClaveDeIdempotenciaEsObligatoriaYDebeSerUuid(String clave) throws Exception {
        MockHttpServletRequestBuilder peticion = con(post("/api/movimientos"), admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content(RETIRO);
        if (!clave.isEmpty()) {
            peticion.header(MovimientoController.IDEMPOTENCY_KEY, clave);
        }

        mvc.perform(peticion)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));

        verifyNoInteractions(registrar);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"numeroCuenta\":\"478758\",\"valor\":-575.001}",
                "{\"numeroCuenta\":\"478758\"}",
                "{\"numeroCuenta\":\"478758; DROP TABLE movimiento\",\"valor\":1}",
                "{\"numeroCuenta\":\"478758\",\"valor\":1,\"descripcion\":\"<script>alert(1)</script>\"}",
                "{\"numeroCuenta\":\"478758\",\"valor\":1,\"saldo\":1000000}"
            })
    void rechazaMovimientosMalFormados(String cuerpo) throws Exception {
        mvc.perform(con(post("/api/movimientos"), admin())
                        .header(MovimientoController.IDEMPOTENCY_KEY, CLAVE.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(registrar);
    }

    @Test
    void listaPorCuentaYDiasEnLaZonaHorariaDelBanco() throws Exception {
        when(consultar.listar(any(), any())).thenReturn(new Pagina<>(List.of(retiro("Retiro", null)), 0, 20, 1));

        mvc.perform(con(get("/api/movimientos"), cliente())
                        .param("numeroCuenta", "478758")
                        .param("fechaInicio", "2022-02-01")
                        .param("fechaFin", "2022-02-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].numeroCuenta").value("478758"));

        verify(consultar)
                .listar(
                        new FiltroMovimientos(
                                new NumeroCuenta("478758"),
                                null,
                                Instant.parse("2022-02-01T05:00:00Z"),
                                Instant.parse("2022-02-11T05:00:00Z")),
                        new SolicitudPagina(0, 20, "fecha", false));
    }

    @Test
    void listaSinFiltrosYValidaElRangoYElOrden() throws Exception {
        when(consultar.listar(any(), any())).thenReturn(new Pagina<>(List.of(), 0, 20, 0));

        mvc.perform(con(get("/api/movimientos"), admin()).param("sort", "valor,asc"))
                .andExpect(status().isOk());
        verify(consultar)
                .listar(new FiltroMovimientos(null, null, null, null), new SolicitudPagina(0, 20, "valor", true));

        mvc.perform(con(get("/api/movimientos"), admin())
                        .param("fechaInicio", "2022-02-10")
                        .param("fechaFin", "2022-02-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(con(get("/api/movimientos"), admin()).param("fechaInicio", "2022-02-10"))
                .andExpect(status().isOk());
        mvc.perform(con(get("/api/movimientos"), admin()).param("fechaFin", "10/02/2022"))
                .andExpect(status().isBadRequest());
        mvc.perform(con(get("/api/movimientos"), admin()).param("sort", "cuenta.clienteId"))
                .andExpect(status().isBadRequest());
        mvc.perform(con(get("/api/movimientos"), admin()).param("numeroCuenta", "1 OR 1=1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultaUnMovimientoYUnIdentificadorInvalidoResponde404() throws Exception {
        when(consultar.obtener(RETIRO_ID)).thenReturn(retiro("Retiro", null));

        mvc.perform(con(get("/api/movimientos/{id}", RETIRO_ID), cliente()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reversoDe").doesNotExist());
        mvc.perform(con(get("/api/movimientos/{id}", "1' OR '1'='1"), cliente()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIMIENTO_NO_ENCONTRADO"));
    }

    @Test
    void elFirewallRechazaRutasConSeparadoresCodificados() throws Exception {
        mvc.perform(con(get("/api/movimientos/{id}", "../cuentas"), cliente())).andExpect(status().isBadRequest());

        verifyNoInteractions(consultar);
    }

    @Test
    void elAdministradorSoloEditaLaDescripcion() throws Exception {
        when(actualizar.actualizarDescripcion(RETIRO_ID, "Retiro en cajero"))
                .thenReturn(retiro("Retiro en cajero", null));

        mvc.perform(con(put("/api/movimientos/{id}", RETIRO_ID), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descripcion\":\"Retiro en cajero\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Retiro en cajero"));
        mvc.perform(con(patch("/api/movimientos/{id}", RETIRO_ID), admin())
                        .contentType("application/merge-patch+json")
                        .content("{\"descripcion\":\"Retiro en cajero\"}"))
                .andExpect(status().isOk());
        mvc.perform(con(patch("/api/movimientos/{id}", RETIRO_ID), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descripcion\":\"x\",\"valor\":1000}"))
                .andExpect(status().isBadRequest());
        mvc.perform(con(put("/api/movimientos/{id}", RETIRO_ID), cliente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descripcion\":\"Retiro\"}"))
                .andExpect(status().isForbidden());

        verify(actualizar, org.mockito.Mockito.times(2)).actualizarDescripcion(RETIRO_ID, "Retiro en cajero");
    }

    @Test
    void elAdministradorRevierteUnMovimiento() throws Exception {
        MovimientoId reversoId = MovimientoId.nuevo();
        MovimientoResultado reverso = new MovimientoResultado(
                reversoId,
                new NumeroCuenta("478758"),
                Instant.parse("2022-02-10T16:00:00Z"),
                TipoMovimiento.DEPOSITO,
                Dinero.de("575"),
                Dinero.de("2000"),
                "Reverso",
                RETIRO_ID);
        when(revertir.revertir(RETIRO_ID)).thenReturn(reverso);

        mvc.perform(con(post("/api/movimientos/{id}/reverso", RETIRO_ID), admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/movimientos/" + reversoId))
                .andExpect(jsonPath("$.reversoDe").value(RETIRO_ID.toString()));
        mvc.perform(con(post("/api/movimientos/{id}/reverso", RETIRO_ID), cliente()))
                .andExpect(status().isForbidden());
    }
}
