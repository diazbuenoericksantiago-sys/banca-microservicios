package com.banca.platform.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.banca.platform.TestKeys;
import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWEHeader;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSADecrypter;
import com.nimbusds.jose.crypto.RSAEncrypter;
import com.nimbusds.jose.jwk.RSAKey;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import org.junit.jupiter.api.Test;

class JweServiceTest {

    private static final KeyPair SERVICIO = TestKeys.rsa(2048);
    private static final KeyPair CLIENTE = TestKeys.rsa(2048);

    private final JweService service =
            new JweService((RSAPrivateKey) SERVICIO.getPrivate(), (RSAPublicKey) SERVICIO.getPublic(), "banca-jwe-1");

    @Test
    void descifraLoQueSeCifroParaElServicio() {
        byte[] json = "{\"valor\":-575}".getBytes(StandardCharsets.UTF_8);

        String jwe = service.cifrar(json, (RSAPublicKey) SERVICIO.getPublic());

        assertThat(jwe.split("\\.")).hasSize(5);
        assertThat(service.descifrar("  " + jwe + "\n")).isEqualTo(json);
    }

    @Test
    void elClientePuedeDescifrarLaRespuestaConSuLlavePrivada() throws Exception {
        String jwe =
                service.cifrar("{\"ok\":true}".getBytes(StandardCharsets.UTF_8), (RSAPublicKey) CLIENTE.getPublic());

        JWEObject parsed = JWEObject.parse(jwe);
        parsed.decrypt(new RSADecrypter(CLIENTE.getPrivate()));

        assertThat(parsed.getHeader().getContentType()).isEqualTo("JSON");
        assertThat(parsed.getPayload().toString()).isEqualTo("{\"ok\":true}");
    }

    @Test
    void rechazaAlgoritmosDistintosDeLosPermitidos() throws Exception {
        JWEObject degradado =
                new JWEObject(new JWEHeader(JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A128GCM), new Payload("{}"));
        degradado.encrypt(new RSAEncrypter((RSAPublicKey) SERVICIO.getPublic()));
        String compacto = degradado.serialize();

        assertThatThrownBy(() -> service.descifrar(compacto))
                .isInstanceOf(JweException.class)
                .hasMessageContaining("RSA-OAEP-256");
    }

    @Test
    void rechazaContenidoQueNoEsJweOCifradoParaOtraLlave() {
        String paraOtro = service.cifrar("{}".getBytes(StandardCharsets.UTF_8), (RSAPublicKey) CLIENTE.getPublic());

        assertThatThrownBy(() -> service.descifrar("no-es-un-jwe")).isInstanceOf(JweException.class);
        assertThatThrownBy(() -> service.descifrar(paraOtro)).isInstanceOf(JweException.class);
    }

    @Test
    void fallaDeFormaControladaSiNoPuedeCifrar() {
        RSAPublicKey invalida = mock(RSAPublicKey.class);
        byte[] contenido = "{}".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.cifrar(contenido, invalida)).isInstanceOf(JweException.class);
    }

    @Test
    void aceptaLaLlavePublicaRsaDelCliente() {
        String jwk =
                new RSAKey.Builder((RSAPublicKey) CLIENTE.getPublic()).build().toJSONString();

        assertThat(service.llavePublicaCliente(jwk)).isEqualTo(CLIENTE.getPublic());
    }

    @Test
    void rechazaLlavesDelClienteAusentesPrivadasDebilesOMalformadas() {
        String privada = new RSAKey.Builder((RSAPublicKey) CLIENTE.getPublic())
                .privateKey((RSAPrivateKey) CLIENTE.getPrivate())
                .build()
                .toJSONString();
        String debil = new RSAKey.Builder((RSAPublicKey) TestKeys.rsa(1024).getPublic())
                .build()
                .toJSONString();

        assertThatThrownBy(() -> service.llavePublicaCliente(null)).isInstanceOf(JweException.class);
        assertThatThrownBy(() -> service.llavePublicaCliente("  ")).isInstanceOf(JweException.class);
        assertThatThrownBy(() -> service.llavePublicaCliente(privada))
                .isInstanceOf(JweException.class)
                .hasMessageContaining("2048");
        assertThatThrownBy(() -> service.llavePublicaCliente(debil)).isInstanceOf(JweException.class);
        assertThatThrownBy(() -> service.llavePublicaCliente("{\"kty\":\"RSA\""))
                .isInstanceOf(JweException.class);
    }

    @Test
    void publicaSoloLaParteSinSecretoDeSuLlave() {
        assertThat(service.jwkPublica())
                .containsEntry("kty", "RSA")
                .containsEntry("use", "enc")
                .containsEntry("alg", "RSA-OAEP-256")
                .containsEntry("kid", "banca-jwe-1")
                .doesNotContainKeys("d", "p", "q");
    }
}
