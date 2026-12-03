package com.banca.platform.security;

import java.security.interfaces.RSAPublicKey;
import java.util.List;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * Construccion de los componentes de validacion de JWT compartidos por todos los servicios.
 *
 * <p>El decodificador fija el algoritmo RS256 (evita {@code alg: none} y la confusion de algoritmos) y valida
 * firma, expiracion, emisor y audiencia.
 */
public final class JwtSupport {

    /** Claim con los roles del usuario. */
    public static final String ROLES_CLAIM = "roles";

    private JwtSupport() {}

    /**
     * Crea un decodificador de JWT firmado con RS256.
     *
     * @param publicKey llave publica del emisor
     * @param issuer emisor esperado
     * @param audience audiencia esperada
     * @return decodificador con validaciones de emisor, audiencia y tiempo
     */
    public static JwtDecoder decoder(RSAPublicKey publicKey, String issuer, String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        OAuth2TokenValidator<Jwt> audienceValidator =
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(audience));
        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), audienceValidator));
        return decoder;
    }

    /**
     * Convierte el claim {@code roles} en autoridades {@code ROLE_*} y usa {@code sub} como principal.
     *
     * @return convertidor de autenticacion
     */
    public static JwtAuthenticationConverter authenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        converter.setPrincipalClaimName(JwtClaimNames.SUB);
        return converter;
    }
}
