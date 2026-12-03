package com.banca.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.banca.platform.TestKeys;
import com.banca.platform.crypto.JweFilter;
import com.banca.platform.crypto.JweService;
import com.banca.platform.error.GlobalExceptionHandler;
import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.security.ProblemDetailSecurityHandlers;
import com.banca.platform.web.CorrelationIdFilter;
import com.banca.platform.web.RequestSizeLimitFilter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

class ChassisAutoConfigurationTest {

    @TempDir
    static Path llaves;

    private static String publica;
    private static String privada;

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withConfiguration(AutoConfigurations.of(
                    ChassisWebAutoConfiguration.class,
                    ChassisSecurityAutoConfiguration.class,
                    ChassisJweAutoConfiguration.class));

    @BeforeAll
    static void generarLlaves() throws IOException {
        KeyPair keys = TestKeys.rsa(2048);
        publica = escribir("publica.pem", TestKeys.publicPem(keys));
        privada = escribir("privada.pem", TestKeys.privatePem(keys));
    }

    private static String escribir(String nombre, Resource pem) throws IOException {
        Path archivo = llaves.resolve(nombre);
        Files.write(archivo, pem.getContentAsByteArray());
        return archivo.toUri().toString();
    }

    @Test
    void registraLosComponentesTransversalesConValoresPorDefecto() {
        runner.run(context -> {
            assertThat(context)
                    .hasSingleBean(ProblemDetailWriter.class)
                    .hasSingleBean(GlobalExceptionHandler.class)
                    .hasSingleBean(CorrelationIdFilter.class)
                    .hasSingleBean(RequestSizeLimitFilter.class)
                    .hasSingleBean(JwtAuthenticationConverter.class)
                    .hasSingleBean(ProblemDetailSecurityHandlers.class)
                    .doesNotHaveBean(JwtDecoder.class)
                    .doesNotHaveBean(JweFilter.class);
            ChassisProperties props = context.getBean(ChassisProperties.class);
            assertThat(props.web().maxBodyBytes()).isEqualTo(65_536);
            assertThat(props.web().maxPageSize()).isEqualTo(100);
            assertThat(props.security().issuer()).isEqualTo("banca-cliente-service");
            assertThat(props.security().audience()).isEqualTo("banca-api");
            assertThat(props.jwe().enabled()).isFalse();
        });
    }

    @Test
    void configuraElDecodificadorJwtConLaLlavePublicaMontada() {
        runner.withPropertyValues(
                        "banca.chassis.security.jwt-public-key=" + publica,
                        "banca.chassis.security.rutas-publicas=/api/auth/token")
                .run(context -> {
                    assertThat(context).hasSingleBean(JwtDecoder.class).hasSingleBean(SecurityFilterChain.class);
                    assertThat(context.getBean(ChassisProperties.class)
                                    .security()
                                    .rutasPublicas())
                            .containsExactly("/api/auth/token");
                });
    }

    @Test
    void activaElCifradoJweSoloCuandoSeHabilita() {
        runner.withPropertyValues(
                        "banca.chassis.jwe.enabled=true",
                        "banca.chassis.jwe.private-key=" + privada,
                        "banca.chassis.jwe.public-key=" + publica)
                .run(context -> {
                    assertThat(context).hasSingleBean(JweService.class).hasSingleBean(JweFilter.class);
                    assertThat(context.getBean(JweService.class).jwkPublica()).containsEntry("kid", "banca-jwe-1");
                });
    }
}
