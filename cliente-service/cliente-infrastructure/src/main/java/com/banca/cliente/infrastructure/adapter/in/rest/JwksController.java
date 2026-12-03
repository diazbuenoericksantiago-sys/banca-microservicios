package com.banca.cliente.infrastructure.adapter.in.rest;

import com.banca.cliente.infrastructure.adapter.out.security.JwtTokenIssuer;
import com.banca.platform.crypto.JweService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Llaves publicas del servicio (RFC 7517): firma de los JWT y, si esta habilitado, cifrado JWE. */
@RestController
@Tag(name = "Seguridad", description = "Llaves publicas")
public class JwksController {

    private final JwtTokenIssuer issuer;
    private final ObjectProvider<JweService> jwe;

    /**
     * Crea el controlador.
     *
     * @param issuer emisor de tokens
     * @param jwe servicio JWE, si esta habilitado
     */
    public JwksController(JwtTokenIssuer issuer, ObjectProvider<JweService> jwe) {
        this.issuer = issuer;
        this.jwe = jwe;
    }

    /**
     * Conjunto de llaves publicas.
     *
     * @return JWKS
     */
    @GetMapping("/api/seguridad/jwks")
    @Operation(summary = "Llaves publicas (JWKS)")
    public ResponseEntity<Map<String, List<Map<String, Object>>>> jwks() {
        List<Map<String, Object>> llaves = new ArrayList<>();
        llaves.add(issuer.jwkPublica());
        jwe.ifAvailable(servicio -> llaves.add(servicio.jwkPublica()));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(Map.of("keys", llaves));
    }
}
