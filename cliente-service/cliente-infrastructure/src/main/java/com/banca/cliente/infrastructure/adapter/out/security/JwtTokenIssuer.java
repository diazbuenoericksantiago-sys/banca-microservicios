package com.banca.cliente.infrastructure.adapter.out.security;

import com.banca.cliente.application.model.Rol;
import com.banca.cliente.application.model.TokenEmitido;
import com.banca.cliente.application.port.out.TokenIssuerPort;
import com.banca.platform.security.JwtSupport;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Emite JWT RS256 de vida corta. Los demas servicios los validan con la llave publica, sin llamar a este
 * servicio.
 */
public class JwtTokenIssuer implements TokenIssuerPort {

    private final RSAKey llave;
    private final JwtEncoder encoder;
    private final Configuracion configuracion;
    private final Clock clock;

    /**
     * Crea el emisor.
     *
     * @param publica llave publica de firma
     * @param privada llave privada de firma
     * @param configuracion emisor, audiencia, vigencia e identificador de llave
     * @param clock reloj del sistema
     */
    public JwtTokenIssuer(RSAPublicKey publica, RSAPrivateKey privada, Configuracion configuracion, Clock clock) {
        this.llave = new RSAKey.Builder(publica)
                .privateKey(privada)
                .keyID(configuracion.keyId())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        this.encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(llave)));
        this.configuracion = configuracion;
        this.clock = clock;
    }

    @Override
    public TokenEmitido emitir(String sujeto, Rol rol) {
        Instant ahora = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(configuracion.issuer())
                .audience(List.of(configuracion.audience()))
                .subject(sujeto)
                .issuedAt(ahora)
                .notBefore(ahora)
                .expiresAt(ahora.plus(configuracion.vigencia()))
                .id(UUID.randomUUID().toString())
                .claim(JwtSupport.ROLES_CLAIM, List.of(rol.name()))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(configuracion.keyId())
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenEmitido(token, configuracion.vigencia().toSeconds(), rol);
    }

    /**
     * Llave publica de firma en formato JWK, para el endpoint JWKS.
     *
     * @return JWK sin la parte privada
     */
    public Map<String, Object> jwkPublica() {
        return llave.toPublicJWK().toJSONObject();
    }

    /**
     * Parametros de emision.
     *
     * @param issuer emisor ({@code iss})
     * @param audience audiencia ({@code aud})
     * @param vigencia duracion del token
     * @param keyId identificador de la llave ({@code kid})
     */
    public record Configuracion(String issuer, String audience, Duration vigencia, String keyId) {}
}
