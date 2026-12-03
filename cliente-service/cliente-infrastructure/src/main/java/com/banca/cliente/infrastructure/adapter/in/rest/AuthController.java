package com.banca.cliente.infrastructure.adapter.in.rest;

import com.banca.cliente.application.model.Credenciales;
import com.banca.cliente.application.model.TokenEmitido;
import com.banca.cliente.application.port.in.AutenticarUseCase;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.LoginRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.TokenResponse;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Emision de tokens de acceso. Limitada en frecuencia para mitigar fuerza bruta. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticacion", description = "Emision de tokens JWT")
public class AuthController {

    private final AutenticarUseCase autenticar;

    /**
     * Crea el controlador.
     *
     * @param autenticar caso de uso de autenticacion
     */
    public AuthController(AutenticarUseCase autenticar) {
        this.autenticar = autenticar;
    }

    /**
     * Autentica y emite un token.
     *
     * @param request credenciales
     * @return token de acceso, sin cache
     */
    @PostMapping(path = "/token", consumes = MediaType.APPLICATION_JSON_VALUE)
    @RateLimiter(name = "login")
    @Operation(
            summary = "Obtener un token",
            description = "Clientes: usuario = identificacion. Operadores: su usuario. Bloqueo tras 5 fallos.")
    public ResponseEntity<TokenResponse> token(@Valid @RequestBody LoginRequest request) {
        TokenEmitido emitido = autenticar.autenticar(new Credenciales(request.usuario(), request.contrasena()));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(new TokenResponse(
                        emitido.token(),
                        "Bearer",
                        emitido.expiraEnSegundos(),
                        emitido.rol().name()));
    }
}
