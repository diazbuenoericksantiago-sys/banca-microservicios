package com.banca.cuenta.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.domain.exception.ClienteNoDisponibleException;
import com.banca.cuenta.domain.exception.ClienteNoEncontradoException;
import com.banca.cuenta.domain.exception.CuentaDomainException;
import com.banca.cuenta.domain.exception.CuentaDuplicadaException;
import com.banca.cuenta.domain.exception.CuentaInactivaException;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.exception.IdempotenciaConflictoException;
import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import com.banca.cuenta.domain.exception.MovimientoYaRevertidoException;
import com.banca.cuenta.domain.exception.SaldoNoDisponibleException;
import com.banca.cuenta.domain.exception.VersionDesactualizadaException;
import com.banca.platform.error.ProblemDetails;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

class CuentaExceptionHandlerTest {

    private final CuentaExceptionHandler handler = new CuentaExceptionHandler();

    static Stream<Arguments> erroresDeNegocio() {
        return Stream.of(
                Arguments.of(new CuentaNoEncontradaException(), 404),
                Arguments.of(new MovimientoNoEncontradoException(), 404),
                Arguments.of(new ClienteNoEncontradoException(), 404),
                Arguments.of(new CuentaDuplicadaException(), 409),
                Arguments.of(new MovimientoYaRevertidoException(), 409),
                Arguments.of(new SaldoNoDisponibleException(), 422),
                Arguments.of(new CuentaInactivaException(), 422),
                Arguments.of(new ClienteNoDisponibleException(), 422),
                Arguments.of(new IdempotenciaConflictoException(), 422),
                Arguments.of(new VersionDesactualizadaException(), 412));
    }

    @ParameterizedTest
    @MethodSource("erroresDeNegocio")
    void cadaErrorDeNegocioTieneSuEstadoYCodigo(CuentaDomainException error, int status) {
        ProblemDetail problema = handler.handleDominio(error);

        assertThat(problema.getStatus()).isEqualTo(status);
        assertThat(problema.getProperties()).containsEntry(ProblemDetails.CODE, error.getCodigo());
        assertThat(problema.getDetail()).isEqualTo(error.getMessage());
    }

    @Test
    void saldoInsuficienteDevuelveElMensajeDelEnunciado() {
        ProblemDetail problema = handler.handleDominio(new SaldoNoDisponibleException());

        assertThat(problema.getDetail()).isEqualTo("Saldo no disponible");
        assertThat(problema.getProperties()).containsEntry(ProblemDetails.CODE, "SALDO_NO_DISPONIBLE");
    }

    @Test
    void unDatoInvalidoIndicaElCampo() {
        ProblemDetail problema = handler.handleDominio(new DatoInvalidoException("valor", "no puede ser cero"));

        assertThat(problema.getStatus()).isEqualTo(400);
        assertThat(problema.getProperties())
                .containsEntry(
                        ProblemDetails.ERRORS, List.of(Map.of("campo", "valor", "mensaje", "no puede ser cero")));
    }

    @Test
    void lasModificacionesConcurrentesProducen409() {
        ProblemDetail problema =
                handler.handleConcurrencia(new ObjectOptimisticLockingFailureException("CuentaEntity", 1L));

        assertThat(problema.getStatus()).isEqualTo(409);
        assertThat(problema.getProperties()).containsEntry(ProblemDetails.CODE, "CONFLICTO_CONCURRENCIA");
    }

    @Test
    void unaCuentaBloqueadaProduce409ConRetryAfter() {
        ResponseEntity<ProblemDetail> respuesta = handler.handleBloqueo(new CannotAcquireLockException("lock timeout"));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        assertThat(respuesta.getBody().getProperties()).containsEntry(ProblemDetails.CODE, "RECURSO_OCUPADO");
    }

    @Test
    void lasViolacionesDeIntegridadNoExponenElEsquema() {
        ProblemDetail problema = handler.handleIntegridad(
                new DataIntegrityViolationException("duplicate key value violates unique constraint uk_reverso_de"));

        assertThat(problema.getStatus()).isEqualTo(409);
        assertThat(problema.getDetail()).doesNotContain("uk_reverso_de");
    }

    @Test
    void elBulkheadLlenoProduce503ConRetryAfter() {
        ResponseEntity<ProblemDetail> respuesta = handler.handleBulkhead(
                BulkheadFullException.createBulkheadFullException(Bulkhead.ofDefaults("reportes")));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(503);
        assertThat(respuesta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("2");
    }

    @Test
    void etagsSinPrecondicionOConValoresInvalidos() {
        assertThat(Etags.de(3)).isEqualTo("\"3\"");
        assertThat(Etags.versionEsperada(null)).isNull();
        assertThat(Etags.versionEsperada("  ")).isNull();
        assertThat(Etags.versionEsperada("*")).isNull();
        assertThat(Etags.versionEsperada("W/\"7\"")).isEqualTo(7L);
        assertThatThrownBy(() -> Etags.versionEsperada("\"x\"")).isInstanceOf(VersionDesactualizadaException.class);
    }
}
