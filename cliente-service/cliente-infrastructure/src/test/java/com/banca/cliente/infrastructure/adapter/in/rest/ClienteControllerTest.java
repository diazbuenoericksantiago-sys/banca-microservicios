package com.banca.cliente.infrastructure.adapter.in.rest;

import static com.banca.cliente.infrastructure.TokensDePrueba.admin;
import static com.banca.cliente.infrastructure.TokensDePrueba.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banca.cliente.application.command.ActualizarClienteCommand;
import com.banca.cliente.application.command.CrearClienteCommand;
import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.application.port.in.ActualizarClienteUseCase;
import com.banca.cliente.application.port.in.AutenticarUseCase;
import com.banca.cliente.application.port.in.ConsultarClienteUseCase;
import com.banca.cliente.application.port.in.CrearClienteUseCase;
import com.banca.cliente.application.port.in.EliminarClienteUseCase;
import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.DatoInvalidoException;
import com.banca.cliente.domain.exception.IdentificacionDuplicadaException;
import com.banca.cliente.domain.exception.OperacionNoPermitidaException;
import com.banca.cliente.domain.exception.VersionDesactualizadaException;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.DatosPersona;
import com.banca.cliente.domain.model.Genero;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Telefono;
import com.banca.cliente.infrastructure.TokensDePrueba;
import com.banca.cliente.infrastructure.adapter.out.security.JwtTokenIssuer;
import com.banca.platform.config.ChassisSecurityAutoConfiguration;
import com.banca.platform.config.ChassisWebAutoConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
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

@WebMvcTest(controllers = ClienteController.class)
@ImportAutoConfiguration({ChassisWebAutoConfiguration.class, ChassisSecurityAutoConfiguration.class})
@Import(ClienteRestMapperImpl.class)
class ClienteControllerTest {

    private static final ClienteId JOSE = ClienteId.nuevo();
    private static final String URL_JOSE = "/api/clientes/" + JOSE;
    private static final String ALTA_JOSE = """
            {"nombre":"Jose Lema","genero":"MASCULINO","edad":35,"identificacion":"1000000001",
             "direccion":"Otavalo sn y principal","telefono":"098254785","contrasena":"1234"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CrearClienteUseCase crear;

    @MockitoBean
    private ConsultarClienteUseCase consultar;

    @MockitoBean
    private ActualizarClienteUseCase actualizar;

    @MockitoBean
    private EliminarClienteUseCase eliminar;

    @MockitoBean
    private AutenticarUseCase autenticar;

    @MockitoBean
    private JwtTokenIssuer issuer;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("banca.chassis.security.jwt-public-key", TokensDePrueba::uriLlavePublica);
    }

    private static ClienteResultado jose(long version) {
        return new ClienteResultado(
                JOSE,
                new DatosPersona(
                        "Jose Lema",
                        Genero.MASCULINO,
                        35,
                        new Identificacion("1000000001"),
                        "Otavalo sn y principal",
                        new Telefono("098254785")),
                true,
                version);
    }

    private static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String tokenDeJose() {
        return token(JOSE.toString(), "CLIENTE");
    }

    @Test
    void elAdministradorRegistraUnClienteYLaRespuestaEnmascaraDatosSensibles() throws Exception {
        when(crear.crear(any())).thenReturn(jose(0));

        mvc.perform(conToken(post("/api/clientes"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA_JOSE))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, URL_JOSE))
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.clienteId").value(JOSE.toString()))
                .andExpect(jsonPath("$.identificacion").value("******0001"))
                .andExpect(jsonPath("$.telefono").value("******785"))
                .andExpect(jsonPath("$.contrasena").doesNotExist())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Content-Security-Policy"));

        ArgumentCaptor<CrearClienteCommand> comando = ArgumentCaptor.forClass(CrearClienteCommand.class);
        verify(crear).crear(comando.capture());
        assertThat(comando.getValue().persona().identificacion().valor()).isEqualTo("1000000001");
        assertThat(comando.getValue().contrasena()).isEqualTo("1234");
        assertThat(comando.getValue().estado()).isTrue();
    }

    @Test
    void sinTokenResponde401YConRolClienteNoPuedeRegistrar() throws Exception {
        mvc.perform(post("/api/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA_JOSE))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
        mvc.perform(conToken(post("/api/clientes"), tokenDeJose())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA_JOSE))
                .andExpect(status().isForbidden());
        verifyNoInteractions(crear);
    }

    @Test
    void rechazaTokensExpiradosOFalsificados() throws Exception {
        mvc.perform(conToken(get(URL_JOSE), TokensDePrueba.expirado())).andExpect(status().isUnauthorized());
        mvc.perform(conToken(get(URL_JOSE), TokensDePrueba.falsificado())).andExpect(status().isUnauthorized());
        verifyNoInteractions(consultar);
    }

    @Test
    void rechazaAsignacionMasivaEInyeccionesSinLlegarAlCasoDeUso() throws Exception {
        String conCampoExtra =
                ALTA_JOSE.replace("\"contrasena\":\"1234\"", "\"contrasena\":\"1234\",\"rol\":\"ADMIN\"");
        String conInyeccion = ALTA_JOSE.replace("Jose Lema", "Jose'); DROP TABLE cliente;--");

        mvc.perform(conToken(post("/api/clientes"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conCampoExtra))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SOLICITUD_INVALIDA"));
        mvc.perform(conToken(post("/api/clientes"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conInyeccion))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].campo").value("nombre"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("DROP"))));
        verifyNoInteractions(crear);
    }

    @Test
    void traduceLosErroresDeNegocioDelAlta() throws Exception {
        when(crear.crear(any()))
                .thenThrow(new IdentificacionDuplicadaException())
                .thenThrow(new DatoInvalidoException("edad", "Debe estar entre 18 y 120"));

        mvc.perform(conToken(post("/api/clientes"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA_JOSE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTIFICACION_DUPLICADA"));
        mvc.perform(conToken(post("/api/clientes"), admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ALTA_JOSE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DATO_INVALIDO"))
                .andExpect(jsonPath("$.errors[0].campo").value("edad"));
    }

    @Test
    void listaConOrdenDeListaBlancaYTamanoAcotado() throws Exception {
        when(consultar.listar(any())).thenReturn(new Pagina<>(List.of(jose(2)), 0, 100, 1));

        mvc.perform(conToken(get("/api/clientes").param("size", "1000").param("sort", "creadoEn,desc"), admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].nombre").value("Jose Lema"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(1));

        ArgumentCaptor<SolicitudPagina> solicitud = ArgumentCaptor.forClass(SolicitudPagina.class);
        verify(consultar).listar(solicitud.capture());
        assertThat(solicitud.getValue()).isEqualTo(new SolicitudPagina(0, 100, "creadoEn", false));
    }

    @Test
    void rechazaOrdenarPorCamposNoPermitidos() throws Exception {
        mvc.perform(conToken(get("/api/clientes").param("sort", "contrasena"), admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SOLICITUD_INVALIDA"));
        verifyNoInteractions(consultar);
    }

    @Test
    void unClienteConsultaSusDatosConEtag() throws Exception {
        when(consultar.obtenerPropio()).thenReturn(jose(4));

        mvc.perform(conToken(get("/api/clientes/me"), tokenDeJose()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"4\""))
                .andExpect(jsonPath("$.nombre").value("Jose Lema"));
    }

    @Test
    void unClienteAjenoOInexistenteRespondeNoEncontrado() throws Exception {
        when(consultar.obtener(JOSE)).thenThrow(new ClienteNoEncontradoException());

        mvc.perform(conToken(get(URL_JOSE), token(ClienteId.nuevo().toString(), "CLIENTE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLIENTE_NO_ENCONTRADO"));
        mvc.perform(conToken(get("/api/clientes/1 OR 1=1"), admin())).andExpect(status().isNotFound());
    }

    @Test
    void elAdministradorReemplazaConPrecondicionDeVersion() throws Exception {
        when(actualizar.actualizar(eq(JOSE), any(), eq(3L))).thenReturn(jose(4));
        String cuerpo = """
                {"nombre":"Jose Lema","genero":"MASCULINO","edad":36,"direccion":"Otavalo sn y principal",
                 "telefono":"098254785","estado":true}
                """;

        mvc.perform(conToken(put(URL_JOSE), admin())
                        .header(HttpHeaders.IF_MATCH, "\"3\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"4\""));

        ArgumentCaptor<ActualizarClienteCommand> comando = ArgumentCaptor.forClass(ActualizarClienteCommand.class);
        verify(actualizar).actualizar(eq(JOSE), comando.capture(), eq(3L));
        assertThat(comando.getValue().edad()).isEqualTo(36);
        assertThat(comando.getValue().contrasena()).isNull();
    }

    @Test
    void unaVersionDesactualizadaOMalformadaResponde412() throws Exception {
        when(actualizar.actualizar(eq(JOSE), any(), eq(1L))).thenThrow(new VersionDesactualizadaException());

        mvc.perform(conToken(patch(URL_JOSE), admin())
                        .header(HttpHeaders.IF_MATCH, "W/\"1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccion\":\"Otavalo y Bolivar\"}"))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("VERSION_DESACTUALIZADA"));
        mvc.perform(conToken(patch(URL_JOSE), admin())
                        .header(HttpHeaders.IF_MATCH, "\"abc\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccion\":\"Otavalo y Bolivar\"}"))
                .andExpect(status().isPreconditionFailed());
    }

    @Test
    void unClienteModificaSuContactoConMergePatch() throws Exception {
        when(actualizar.actualizar(eq(JOSE), any(), isNull())).thenReturn(jose(1));

        mvc.perform(conToken(patch(URL_JOSE), tokenDeJose())
                        .contentType("application/merge-patch+json")
                        .content("{\"telefono\":\"0991234567\",\"contrasena\":\"5678\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<ActualizarClienteCommand> comando = ArgumentCaptor.forClass(ActualizarClienteCommand.class);
        verify(actualizar).actualizar(eq(JOSE), comando.capture(), isNull());
        assertThat(comando.getValue().telefono()).isEqualTo(new Telefono("0991234567"));
        assertThat(comando.getValue().nombre()).isNull();
    }

    @Test
    void unClienteQueIntentaCambiarSuEstadoRecibe403() throws Exception {
        when(actualizar.actualizar(eq(JOSE), any(), any())).thenThrow(new OperacionNoPermitidaException());

        mvc.perform(conToken(patch(URL_JOSE), tokenDeJose())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":false}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OPERACION_NO_PERMITIDA"));
    }

    @Test
    void elAdministradorEliminaLogicamente() throws Exception {
        mvc.perform(conToken(delete(URL_JOSE), admin()).header(HttpHeaders.IF_MATCH, "*"))
                .andExpect(status().isNoContent());

        verify(eliminar).eliminar(JOSE, null);
    }

    @Test
    void eliminarUnClienteInexistenteResponde404() throws Exception {
        doThrow(new ClienteNoEncontradoException()).when(eliminar).eliminar(any(), any());

        mvc.perform(conToken(delete(URL_JOSE), admin())).andExpect(status().isNotFound());
    }
}
