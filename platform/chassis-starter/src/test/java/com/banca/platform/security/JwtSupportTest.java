package com.banca.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.platform.TestKeys;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtSupportTest {

    private static final String ISSUER = "banca-cliente-service";
    private static final String AUDIENCE = "banca-api";

    private final KeyPair keys = TestKeys.rsa(2048);
    private final JwtDecoder decoder = JwtSupport.decoder((RSAPublicKey) keys.getPublic(), ISSUER, AUDIENCE);

    private String token(KeyPair firma, String issuer, String audience, Instant expira) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("c0a8012e-0000-4000-8000-000000000001")
                .issuer(issuer)
                .audience(audience)
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expira))
                .claim(JwtSupport.ROLES_CLAIM, List.of("CLIENTE"))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(firma.getPrivate()));
        return jwt.serialize();
    }

    @Test
    void aceptaTokensFirmadosPorElEmisorConfiguradoYMapeaRoles() throws Exception {
        Jwt jwt = decoder.decode(token(keys, ISSUER, AUDIENCE, Instant.now().plusSeconds(300)));

        AbstractAuthenticationToken auth = JwtSupport.authenticationConverter().convert(jwt);

        assertThat(auth.getName()).isEqualTo("c0a8012e-0000-4000-8000-000000000001");
        assertThat(auth.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .filteredOn(authority -> authority.startsWith("ROLE_"))
                .containsExactly("ROLE_CLIENTE");
    }

    @Test
    void rechazaTokensConOtraAudiencia() throws Exception {
        String token = token(keys, ISSUER, "otra-api", Instant.now().plusSeconds(300));

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaTokensDeOtroEmisorOExpirados() throws Exception {
        String otroEmisor = token(keys, "atacante", AUDIENCE, Instant.now().plusSeconds(300));
        String expirado = token(keys, ISSUER, AUDIENCE, Instant.now().minusSeconds(3600));

        assertThatThrownBy(() -> decoder.decode(otroEmisor)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decoder.decode(expirado)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaTokensFirmadosConOtraLlave() throws Exception {
        String falsificado =
                token(TestKeys.rsa(2048), ISSUER, AUDIENCE, Instant.now().plusSeconds(300));

        assertThatThrownBy(() -> decoder.decode(falsificado)).isInstanceOf(JwtException.class);
    }
}
