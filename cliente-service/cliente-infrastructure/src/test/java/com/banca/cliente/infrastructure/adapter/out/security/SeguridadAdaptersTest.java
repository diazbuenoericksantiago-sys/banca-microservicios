package com.banca.cliente.infrastructure.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.banca.cliente.application.model.Rol;
import com.banca.cliente.application.model.TokenEmitido;
import com.banca.cliente.infrastructure.TokensDePrueba;
import com.banca.platform.security.JwtSupport;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

class SeguridadAdaptersTest {

    private final SpringUsuarioActual usuarioActual = new SpringUsuarioActual();

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void bcryptUsaSalYPrefijoDeAlgoritmo() {
        BcryptPasswordHasher hasher = new BcryptPasswordHasher();

        String hash = hasher.hash("1234");

        assertThat(hash).startsWith("{bcrypt}$2a$").isNotEqualTo(hasher.hash("1234"));
        assertThat(hasher.coincide("1234", hash)).isTrue();
        assertThat(hasher.coincide("4321", hash)).isFalse();
    }

    @Test
    void emiteTokensQueElResourceServerAcepta() {
        RSAPublicKey publica = (RSAPublicKey) TokensDePrueba.LLAVES.getPublic();
        JwtTokenIssuer issuer = new JwtTokenIssuer(
                publica,
                (RSAPrivateKey) TokensDePrueba.LLAVES.getPrivate(),
                new JwtTokenIssuer.Configuracion(
                        "banca-cliente-service", "banca-api", Duration.ofMinutes(15), "banca-jwt-1"),
                Clock.systemUTC());

        TokenEmitido emitido = issuer.emitir("c0a8012e-0000-4000-8000-000000000001", Rol.CLIENTE);
        Jwt jwt = JwtSupport.decoder(publica, "banca-cliente-service", "banca-api")
                .decode(emitido.token());

        assertThat(emitido.expiraEnSegundos()).isEqualTo(900);
        assertThat(jwt.getSubject()).isEqualTo("c0a8012e-0000-4000-8000-000000000001");
        assertThat(jwt.getClaimAsStringList(JwtSupport.ROLES_CLAIM)).containsExactly("CLIENTE");
        assertThat(jwt.getHeaders()).containsEntry("kid", "banca-jwt-1");
        assertThat(jwt.getId()).isNotBlank();
        assertThat(ChronoUnit.SECONDS.between(jwt.getIssuedAt(), jwt.getExpiresAt()))
                .isEqualTo(900);
        assertThat(issuer.jwkPublica())
                .containsEntry("kid", "banca-jwt-1")
                .containsEntry("use", "sig")
                .doesNotContainKeys("d", "p", "q");
    }

    @Test
    void elUsuarioActualSeTomaDelContextoDeSeguridad() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("operador-1", null, "ROLE_ADMIN"));

        assertThat(usuarioActual.sujeto()).isEqualTo("operador-1");
        assertThat(usuarioActual.esAdmin()).isTrue();
    }

    @Test
    void unClienteNoEsAdministradorYSinAutenticacionNoHaySujeto() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("cliente-1", null, "ROLE_CLIENTE"));
        assertThat(usuarioActual.esAdmin()).isFalse();

        SecurityContextHolder.clearContext();
        assertThat(usuarioActual.sujeto()).isEmpty();
        assertThat(usuarioActual.esAdmin()).isFalse();
    }
}
