package com.banca.platform.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.platform.TestKeys;
import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.ProblemDetailWriter;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jose.crypto.RSADecrypter;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class JweFilterTest {

    private static final KeyPair SERVICIO = TestKeys.rsa(2048);
    private static final KeyPair CLIENTE = TestKeys.rsa(2048);
    private static final String JSON = "{\"numeroCuenta\":\"478758\",\"valor\":-575}";

    private final JweService service =
            new JweService((RSAPrivateKey) SERVICIO.getPrivate(), (RSAPublicKey) SERVICIO.getPublic(), "banca-jwe-1");
    private final JweFilter filter =
            new JweFilter(service, new ProblemDetailWriter(JsonMapper.builder().build()));
    private final AtomicReference<HttpServletRequest> recibida = new AtomicReference<>();

    private String cifradoParaServicio(String contenido) {
        return service.cifrar(contenido.getBytes(StandardCharsets.UTF_8), (RSAPublicKey) SERVICIO.getPublic());
    }

    private static String jwkCliente() {
        return new RSAKey.Builder((RSAPublicKey) CLIENTE.getPublic()).build().toJSONString();
    }

    private FilterChain chainQueResponde(String respuesta) {
        return (req, res) -> {
            recibida.set((HttpServletRequest) req);
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            res.getOutputStream().write(respuesta.getBytes(StandardCharsets.UTF_8));
        };
    }

    @Test
    void sinEncabezadosJoseLaPeticionPasaIntacta() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/movimientos");
        request.setContentType(MediaType.APPLICATION_JSON_VALUE);
        request.setContent(JSON.getBytes(StandardCharsets.UTF_8));

        filter.doFilter(request, new MockHttpServletResponse(), chainQueResponde("{}"));

        assertThat(recibida.get()).isSameAs(request);
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 2);
    }

    @Test
    void descifraElCuerpoYLoEntregaComoJson() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/movimientos");
        request.setContentType(JweFilter.APPLICATION_JOSE);
        request.addHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        request.setContent(cifradoParaServicio(JSON).getBytes(StandardCharsets.US_ASCII));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainQueResponde("{\"ok\":true}"));

        HttpServletRequest peticion = recibida.get();
        assertThat(peticion.getContentType()).isEqualTo(MediaType.APPLICATION_JSON_VALUE);
        assertThat(peticion.getHeader(HttpHeaders.CONTENT_TYPE)).isEqualTo(MediaType.APPLICATION_JSON_VALUE);
        assertThat(Collections.list(peticion.getHeaders("content-type")))
                .containsExactly(MediaType.APPLICATION_JSON_VALUE);
        assertThat(peticion.getHeader(HttpHeaders.ACCEPT)).isEqualTo(MediaType.APPLICATION_JSON_VALUE);
        assertThat(peticion.getContentLength()).isEqualTo(JSON.length());
        assertThat(peticion.getContentLengthLong()).isEqualTo(JSON.length());
        assertThat(peticion.getReader().readLine()).isEqualTo(JSON);
        assertThat(response.getContentAsString()).isEqualTo("{\"ok\":true}");
    }

    @Test
    void elFlujoDelCuerpoDescifradoSeLeeComoUnStreamSincrono() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/movimientos");
        request.setContentType(JweFilter.APPLICATION_JOSE);
        request.setContent(cifradoParaServicio("{}").getBytes(StandardCharsets.US_ASCII));

        filter.doFilter(request, new MockHttpServletResponse(), chainQueResponde("{}"));

        ServletInputStream in = recibida.get().getInputStream();
        assertThat(in.isReady()).isTrue();
        assertThat(in.isFinished()).isFalse();
        assertThat(in.readAllBytes()).isEqualTo("{}".getBytes(StandardCharsets.UTF_8));
        assertThat(in.isFinished()).isTrue();
        assertThatThrownBy(() -> in.setReadListener(null)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void cifraLaRespuestaConLaLlaveDelCliente() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cuentas/478758");
        request.addHeader(HttpHeaders.ACCEPT, JweFilter.APPLICATION_JOSE);
        request.addHeader(JweFilter.CLIENT_JWK_HEADER, jwkCliente());
        request.setContent("sin-cifrar".getBytes(StandardCharsets.UTF_8));
        request.setContentType(MediaType.TEXT_PLAIN_VALUE);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainQueResponde("{\"saldoDisponible\":1425.00}"));

        HttpServletRequest peticion = recibida.get();
        assertThat(peticion.getHeader(HttpHeaders.ACCEPT)).isEqualTo(MediaType.APPLICATION_JSON_VALUE);
        assertThat(Collections.list(peticion.getHeaders(HttpHeaders.ACCEPT)))
                .containsExactly(MediaType.APPLICATION_JSON_VALUE);
        assertThat(peticion.getHeader("X-Otro")).isNull();
        assertThat(Collections.list(peticion.getHeaders("X-Otro"))).isEmpty();
        assertThat(peticion.getContentType()).isEqualTo(MediaType.TEXT_PLAIN_VALUE);
        assertThat(peticion.getContentLength()).isEqualTo("sin-cifrar".length());
        assertThat(peticion.getContentLengthLong()).isEqualTo("sin-cifrar".length());
        assertThat(peticion.getInputStream().readAllBytes()).isEqualTo("sin-cifrar".getBytes(StandardCharsets.UTF_8));

        assertThat(response.getContentType()).isEqualTo(JweFilter.APPLICATION_JOSE);
        JWEObject jwe = JWEObject.parse(response.getContentAsString());
        jwe.decrypt(new RSADecrypter(CLIENTE.getPrivate()));
        assertThat(jwe.getPayload().toString()).isEqualTo("{\"saldoDisponible\":1425.00}");
    }

    @Test
    void sinLlaveDelClienteNoSePuedeCifrarLaRespuesta() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cuentas/478758");
        request.addHeader(HttpHeaders.ACCEPT, "Application/JOSE");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainQueResponde("{}"));

        assertThat(recibida.get()).isNull();
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString())
                .contains(ErrorCodes.JWE_INVALIDO)
                .contains("X-Client-Jwk");
    }

    @Test
    void unCuerpoJoseInvalidoSeRechazaSinLlegarAlControlador() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/movimientos");
        request.setContentType(JweFilter.APPLICATION_JOSE);
        request.setContent("eyJhbGciOiJub25lIn0.e30.".getBytes(StandardCharsets.US_ASCII));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainQueResponde("{}"));

        assertThat(recibida.get()).isNull();
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString()).contains(ErrorCodes.JWE_INVALIDO);
    }
}
