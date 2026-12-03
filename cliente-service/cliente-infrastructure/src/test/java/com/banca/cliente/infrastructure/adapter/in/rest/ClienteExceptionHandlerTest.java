package com.banca.cliente.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cliente.domain.exception.VersionDesactualizadaException;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

class ClienteExceptionHandlerTest {

    private final ClienteExceptionHandler handler = new ClienteExceptionHandler();

    @Test
    void lasModificacionesConcurrentesProducen409() {
        ProblemDetail problema =
                handler.handleConcurrencia(new ObjectOptimisticLockingFailureException("ClienteEntity", 1L));

        assertThat(problema.getStatus()).isEqualTo(409);
        assertThat(problema.getProperties()).containsEntry("code", "CONFLICTO_CONCURRENCIA");
    }

    @Test
    void lasViolacionesDeIntegridadNoExponenElEsquema() {
        ProblemDetail problema = handler.handleIntegridad(
                new DataIntegrityViolationException("duplicate key value violates unique constraint persona_pkey"));

        assertThat(problema.getStatus()).isEqualTo(409);
        assertThat(problema.getDetail()).doesNotContain("persona_pkey");
    }

    @Test
    void elLimiteDeFrecuenciaProduce429ConRetryAfter() {
        ResponseEntity<ProblemDetail> respuesta =
                handler.handleRateLimit(RequestNotPermitted.createRequestNotPermitted(RateLimiter.ofDefaults("login")));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(429);
        assertThat(respuesta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
    }

    @Test
    void etagsSinPrecondicionOConValoresInvalidos() {
        assertThat(Etags.versionEsperada(null)).isNull();
        assertThat(Etags.versionEsperada("  ")).isNull();
        assertThat(Etags.versionEsperada("*")).isNull();
        assertThat(Etags.versionEsperada("7")).isEqualTo(7L);
        assertThatThrownBy(() -> Etags.versionEsperada("W/\"x\"")).isInstanceOf(VersionDesactualizadaException.class);
    }
}
