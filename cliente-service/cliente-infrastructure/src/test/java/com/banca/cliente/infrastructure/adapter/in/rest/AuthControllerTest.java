package com.banca.cliente.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banca.cliente.application.model.Credenciales;
import com.banca.cliente.application.model.Rol;
import com.banca.cliente.application.model.TokenEmitido;
import com.banca.cliente.application.port.in.AutenticarUseCase;
import com.banca.cliente.domain.exception.CredencialesInvalidasException;
import com.banca.cliente.infrastructure.TokensDePrueba;
import com.banca.cliente.infrastructure.adapter.out.security.JwtTokenIssuer;
import com.banca.platform.config.ChassisSecurityAutoConfiguration;
import com.banca.platform.config.ChassisWebAutoConfiguration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AuthController.class, JwksController.class})
@ImportAutoConfiguration({ChassisWebAutoConfiguration.class, ChassisSecurityAutoConfiguration.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AutenticarUseCase autenticar;

    @MockitoBean
    private JwtTokenIssuer issuer;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("banca.chassis.security.jwt-public-key", TokensDePrueba::uriLlavePublica);
        registry.add("banca.chassis.security.rutas-publicas", () -> "/api/auth/token,/api/seguridad/jwks");
    }

    @Test
    void emiteUnTokenSinCacheParaCredencialesValidas() throws Exception {
        when(autenticar.autenticar(any())).thenReturn(new TokenEmitido("eyJ.token.firmado", 900, Rol.CLIENTE));

        mvc.perform(post("/api/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"1000000001\",\"contrasena\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.accessToken").value("eyJ.token.firmado"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.rol").value("CLIENTE"));

        ArgumentCaptor<Credenciales> credenciales = ArgumentCaptor.forClass(Credenciales.class);
        verify(autenticar).autenticar(credenciales.capture());
        assertThat(credenciales.getValue().usuario()).isEqualTo("1000000001");
    }

    @Test
    void credencialesInvalidasProducen401Generico() throws Exception {
        when(autenticar.autenticar(any())).thenThrow(new CredencialesInvalidasException());

        mvc.perform(post("/api/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"1000000001\",\"contrasena\":\"0000\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
    }

    @Test
    void credencialesIncompletasProducen400() throws Exception {
        mvc.perform(post("/api/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));
    }

    @Test
    void publicaLasLlavesSinAutenticacion() throws Exception {
        when(issuer.jwkPublica()).thenReturn(Map.of("kty", "RSA", "kid", "banca-jwt-1", "use", "sig"));

        mvc.perform(get("/api/seguridad/jwks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kid").value("banca-jwt-1"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, public"));
    }
}
