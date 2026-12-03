package com.banca.cuenta.infrastructure.adapter.in.rest;

import static com.banca.cuenta.infrastructure.TokensDePrueba.admin;
import static com.banca.cuenta.infrastructure.TokensDePrueba.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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

import com.banca.cuenta.application.command.AbrirCuentaCommand;
import com.banca.cuenta.application.command.ActualizarCuentaCommand;
import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.in.AbrirCuentaUseCase;
import com.banca.cuenta.application.port.in.ActualizarCuentaUseCase;
import com.banca.cuenta.application.port.in.ConsultarCuentaUseCase;
import com.banca.cuenta.domain.exception.ClienteNoDisponibleException;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import com.banca.cuenta.infrastructure.TokensDePrueba;
import com.banca.platform.config.ChassisSecurityAutoConfiguration;
import com.banca.platform.config.ChassisWebAutoConfiguration;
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

@WebMvcTest(controllers = CuentaController.class)
@ImportAutoConfiguration({ChassisWebAutoConfiguration.class, ChassisSecurityAutoConfiguration.class})
@Import(RestDePrueba.class)
class CuentaControllerTest {

    private static final ClienteId JOSE = new ClienteId(UUID.randomUUID());
    private static final String ALTA = """
            {"numeroCuenta":"478758","tipo":"ahorros","saldoInicial":2000,"clienteId":"%s"}
            """.formatted(JOSE);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AbrirCuentaUseCase abrir;

    @MockitoBean
    private ConsultarCuentaUseCase consultar;

    @MockitoBean
    private ActualizarCuentaUseCase actualizar;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("banca.chassis.security.jwt-public-key", TokensDePrueba::uriLlavePublica);
    }

    private static CuentaResultado cuenta(long version) {
        return new CuentaResultado(
                new NumeroCuenta("478758"),
                TipoCuenta.AHORROS,
                Dinero.de("2000"),
                Dinero.de("1425"),
                true,
                JOSE,
                version);
    }

    private static MockHttpServletRequestBuilder con(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String tokenDeJose() {
        return token(JOSE.toString(), "CLIENTE");
    }

    @Test
    void elAdministradorAbreUnaCuentaActivaPorDefecto() throws Exception {
        when(abrir.abrir(any())).thenReturn(cuenta(0));

        mvc.perform(con(post("/api/cuentas"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/cuentas/478758"))
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.numeroCuenta").value("478758"))
                .andExpect(jsonPath("$.tipo").value("Ahorros"))
                .andExpect(jsonPath("$.saldoInicial").value(2000.00))
                .andExpect(jsonPath("$.saldoDisponible").value(1425.00))
                .andExpect(jsonPath("$.estado").value(true))
                .andExpect(jsonPath("$.clienteId").value(JOSE.toString()));

        ArgumentCaptor<AbrirCuentaCommand> comando = ArgumentCaptor.forClass(AbrirCuentaCommand.class);
        verify(abrir).abrir(comando.capture());
        assertThat(comando.getValue())
                .isEqualTo(new AbrirCuentaCommand(
                        new NumeroCuenta("478758"), TipoCuenta.AHORROS, Dinero.de("2000"), true, JOSE));
    }

    @Test
    void unClienteNoPuedeAbrirCuentas() throws Exception {
        mvc.perform(con(post("/api/cuentas"), tokenDeJose())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA))
                .andExpect(status().isForbidden());

        verifyNoInteractions(abrir);
    }

    @Test
    void sinTokenSeResponde401() throws Exception {
        mvc.perform(get("/api/cuentas/478758")).andExpect(status().isUnauthorized());
    }

    @Test
    void siElClienteAunNoLlegoPorEventosSeResponde422() throws Exception {
        when(abrir.abrir(any())).thenThrow(new ClienteNoDisponibleException());

        mvc.perform(con(post("/api/cuentas"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("CLIENTE_NO_DISPONIBLE"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"numeroCuenta\":\"478758' OR '1'='1\",\"tipo\":\"Ahorros\",\"saldoInicial\":1,\"clienteId\":\"%s\"}",
                "{\"numeroCuenta\":\"478758\",\"tipo\":\"Plazo fijo\",\"saldoInicial\":1,\"clienteId\":\"%s\"}",
                "{\"numeroCuenta\":\"478758\",\"tipo\":\"Ahorros\",\"saldoInicial\":-1,\"clienteId\":\"%s\"}",
                "{\"numeroCuenta\":\"478758\",\"tipo\":\"Ahorros\",\"saldoInicial\":1.001,\"clienteId\":\"%s\"}",
                "{\"numeroCuenta\":\"478758\",\"tipo\":\"Ahorros\",\"saldoInicial\":1,\"clienteId\":\"1 OR 1=1\"}",
                "{\"numeroCuenta\":\"478758\",\"tipo\":\"Ahorros\",\"saldoInicial\":1,\"clienteId\":\"%s\","
                        + "\"saldoDisponible\":1000000}"
            })
    void rechazaEntradasMaliciosasOFueraDeReglaSinTocarElCasoDeUso(String plantilla) throws Exception {
        mvc.perform(con(post("/api/cuentas"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantilla.formatted(JOSE)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(abrir);
    }

    @Test
    void listaConFiltroPorTitularYOrdenPermitido() throws Exception {
        when(consultar.listar(any(), any())).thenReturn(new Pagina<>(List.of(cuenta(1)), 0, 5, 1));

        mvc.perform(con(get("/api/cuentas"), admin())
                        .param("clienteId", JOSE.toString())
                        .param("sort", "creadoEn,desc")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].numeroCuenta").value("478758"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(1));

        verify(consultar).listar(JOSE, new SolicitudPagina(0, 5, "creadoEn", false));
    }

    @Test
    void sinFiltroSeListanTodasYUnOrdenNoPermitidoSeRechaza() throws Exception {
        when(consultar.listar(any(), any())).thenReturn(new Pagina<>(List.of(), 0, 20, 0));

        mvc.perform(con(get("/api/cuentas"), tokenDeJose())).andExpect(status().isOk());
        verify(consultar).listar(isNull(), eq(new SolicitudPagina(0, 20, "numeroCuenta", true)));

        mvc.perform(con(get("/api/cuentas"), admin()).param("sort", "saldoDisponible;DROP TABLE cuenta"))
                .andExpect(status().isBadRequest());
        mvc.perform(con(get("/api/cuentas"), admin()).param("clienteId", "1 OR 1=1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultaUnaCuentaConSuEtag() throws Exception {
        when(consultar.obtener(new NumeroCuenta("478758"))).thenReturn(cuenta(4));

        mvc.perform(con(get("/api/cuentas/478758"), tokenDeJose()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"4\""))
                .andExpect(jsonPath("$.saldoDisponible").value(1425.00));
    }

    @Test
    void unaCuentaAjenaOInexistenteResponde404SinRevelarElFormato() throws Exception {
        when(consultar.obtener(any())).thenThrow(new CuentaNoEncontradaException());

        mvc.perform(con(get("/api/cuentas/225487"), tokenDeJose()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CUENTA_NO_ENCONTRADA"));
        mvc.perform(con(get("/api/cuentas/{numero}", "abc' OR 1=1"), admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CUENTA_NO_ENCONTRADA"));
    }

    @Test
    void elAdministradorReemplazaYModificaConPrecondicion() throws Exception {
        when(actualizar.actualizar(any(), any(), any())).thenReturn(cuenta(4));

        mvc.perform(con(put("/api/cuentas/478758"), admin())
                        .header(HttpHeaders.IF_MATCH, "\"3\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"Corriente\",\"estado\":false}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"4\""));
        verify(actualizar)
                .actualizar(new NumeroCuenta("478758"), new ActualizarCuentaCommand(TipoCuenta.CORRIENTE, false), 3L);

        mvc.perform(con(patch("/api/cuentas/478758"), admin())
                        .contentType("application/merge-patch+json")
                        .content("{\"estado\":false}"))
                .andExpect(status().isOk());
        verify(actualizar).actualizar(new NumeroCuenta("478758"), new ActualizarCuentaCommand(null, false), null);

        mvc.perform(con(patch("/api/cuentas/478758"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"corriente\"}"))
                .andExpect(status().isOk());
        verify(actualizar)
                .actualizar(new NumeroCuenta("478758"), new ActualizarCuentaCommand(TipoCuenta.CORRIENTE, null), null);
    }

    @Test
    void unClienteNoPuedeModificarCuentasNiCambiarElSaldo() throws Exception {
        mvc.perform(con(patch("/api/cuentas/478758"), tokenDeJose())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":false}"))
                .andExpect(status().isForbidden());
        mvc.perform(con(put("/api/cuentas/478758"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"Ahorros\",\"estado\":true,\"saldoInicial\":9999}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(actualizar);
    }
}
