package com.banca.platform.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;

/**
 * Propiedades del chassis transversal ({@code banca.chassis.*}).
 *
 * @param security validacion de tokens JWT emitidos por el servicio de clientes
 * @param jwe cifrado opcional de peticiones/respuestas con JWE
 * @param web limites y defaults de la capa web
 */
@ConfigurationProperties(prefix = "banca.chassis")
public record ChassisProperties(
        @DefaultValue Security security,
        @DefaultValue Jwe jwe,
        @DefaultValue Web web) {

    /**
     * Configuracion del resource server.
     *
     * @param jwtPublicKey llave publica RSA (PEM X.509) para verificar la firma de los JWT
     * @param issuer emisor esperado ({@code iss})
     * @param audience audiencia esperada ({@code aud})
     * @param rutasPublicas rutas propias del servicio que no exigen token (ademas de health, info, metricas y
     *     OpenAPI)
     */
    public record Security(
            Resource jwtPublicKey,
            @DefaultValue("banca-cliente-service") String issuer,
            @DefaultValue("banca-api") String audience,
            @DefaultValue List<String> rutasPublicas) {}

    /**
     * Configuracion del cifrado de payloads con JWE (RSA-OAEP-256 + A256GCM).
     *
     * @param enabled activa el filtro de cifrado/descifrado
     * @param privateKey llave privada RSA (PEM PKCS#8) para descifrar peticiones
     * @param publicKey llave publica RSA (PEM X.509) publicada para que los clientes cifren
     * @param keyId identificador de la llave publicada ({@code kid})
     */
    public record Jwe(
            @DefaultValue("false") boolean enabled,
            Resource privateKey,
            Resource publicKey,
            @DefaultValue("banca-jwe-1") String keyId) {}

    /**
     * Limites de la capa web.
     *
     * @param maxBodyBytes tamano maximo aceptado del cuerpo de una peticion
     * @param maxPageSize tamano maximo de pagina en listados
     */
    public record Web(
            @DefaultValue("65536") long maxBodyBytes,
            @DefaultValue("100") int maxPageSize) {}
}
