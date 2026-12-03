package com.banca.cuenta.infrastructure.adapter.in.rest;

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
import io.github.resilience4j.bulkhead.BulkheadFullException;
import java.util.List;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los errores de negocio y de concurrencia a respuestas RFC 9457. Tiene prioridad sobre el manejador
 * generico del chassis.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CuentaExceptionHandler {

    private static final String TITULO_CONFLICTO = "Conflicto";
    private static final String TITULO_NO_PROCESABLE = "Operacion no procesable";

    /**
     * Errores de negocio. El {@code switch} sobre la jerarquia sellada es exhaustivo: un error nuevo sin
     * mapear no compila.
     *
     * @param ex error de negocio
     * @return problema con el estado HTTP correspondiente
     */
    @ExceptionHandler(CuentaDomainException.class)
    public ProblemDetail handleDominio(CuentaDomainException ex) {
        Mapeo mapeo = switch (ex) {
            case CuentaNoEncontradaException e -> new Mapeo(HttpStatus.NOT_FOUND, "No encontrado");
            case MovimientoNoEncontradoException e -> new Mapeo(HttpStatus.NOT_FOUND, "No encontrado");
            case ClienteNoEncontradoException e -> new Mapeo(HttpStatus.NOT_FOUND, "No encontrado");
            case CuentaDuplicadaException e -> new Mapeo(HttpStatus.CONFLICT, TITULO_CONFLICTO);
            case MovimientoYaRevertidoException e -> new Mapeo(HttpStatus.CONFLICT, TITULO_CONFLICTO);
            case DatoInvalidoException e -> new Mapeo(HttpStatus.BAD_REQUEST, "Solicitud invalida");
            case SaldoNoDisponibleException e -> new Mapeo(HttpStatus.UNPROCESSABLE_CONTENT, TITULO_NO_PROCESABLE);
            case CuentaInactivaException e -> new Mapeo(HttpStatus.UNPROCESSABLE_CONTENT, TITULO_NO_PROCESABLE);
            case ClienteNoDisponibleException e -> new Mapeo(HttpStatus.UNPROCESSABLE_CONTENT, TITULO_NO_PROCESABLE);
            case IdempotenciaConflictoException e -> new Mapeo(HttpStatus.UNPROCESSABLE_CONTENT, TITULO_NO_PROCESABLE);
            case VersionDesactualizadaException e ->
                new Mapeo(HttpStatus.PRECONDITION_FAILED, "Version desactualizada");
        };
        ProblemDetail problem = ProblemDetails.of(mapeo.status(), ex.getCodigo(), mapeo.titulo(), ex.getMessage());
        if (ex instanceof DatoInvalidoException invalido) {
            problem.setProperty(
                    ProblemDetails.ERRORS, List.of(Map.of("campo", invalido.getCampo(), "mensaje", ex.getMessage())));
        }
        return problem;
    }

    /**
     * Dos operaciones modificaron la misma cuenta al mismo tiempo.
     *
     * @param ex conflicto de version detectado por JPA
     * @return problema 409
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail handleConcurrencia(ObjectOptimisticLockingFailureException ex) {
        return ProblemDetails.of(
                HttpStatus.CONFLICT,
                "CONFLICTO_CONCURRENCIA",
                TITULO_CONFLICTO,
                "La cuenta fue modificada al mismo tiempo por otra operacion. Reintente");
    }

    /**
     * La cuenta esta bloqueada por otra operacion y se agoto la espera del bloqueo.
     *
     * @param ex fallo al adquirir el bloqueo pesimista
     * @return problema 409 con {@code Retry-After}
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleBloqueo(PessimisticLockingFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(ProblemDetails.of(
                        HttpStatus.CONFLICT,
                        "RECURSO_OCUPADO",
                        TITULO_CONFLICTO,
                        "La cuenta esta siendo procesada por otra operacion. Reintente con la misma Idempotency-Key"));
    }

    /**
     * Violacion de una restriccion de la base de datos (por ejemplo, una cuenta creada en paralelo).
     *
     * @param ex violacion de integridad
     * @return problema 409 sin detalles del esquema
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegridad(DataIntegrityViolationException ex) {
        return ProblemDetails.of(
                HttpStatus.CONFLICT,
                "CONFLICTO",
                TITULO_CONFLICTO,
                "La operacion entra en conflicto con datos existentes");
    }

    /**
     * Demasiados reportes en curso.
     *
     * @param ex rechazo del bulkhead
     * @return problema 503 con {@code Retry-After}
     */
    @ExceptionHandler(BulkheadFullException.class)
    public ResponseEntity<ProblemDetail> handleBulkhead(BulkheadFullException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "2")
                .body(ProblemDetails.of(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "CAPACIDAD_AGOTADA",
                        "Servicio ocupado",
                        "Hay demasiados reportes en curso. Intente nuevamente en unos segundos"));
    }

    private record Mapeo(HttpStatus status, String titulo) {}
}
