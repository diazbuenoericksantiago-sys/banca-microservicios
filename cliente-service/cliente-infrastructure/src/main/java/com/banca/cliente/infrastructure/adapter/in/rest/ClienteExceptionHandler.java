package com.banca.cliente.infrastructure.adapter.in.rest;

import com.banca.cliente.domain.exception.ClienteDomainException;
import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.CredencialesInvalidasException;
import com.banca.cliente.domain.exception.DatoInvalidoException;
import com.banca.cliente.domain.exception.IdentificacionDuplicadaException;
import com.banca.cliente.domain.exception.OperacionNoPermitidaException;
import com.banca.cliente.domain.exception.VersionDesactualizadaException;
import com.banca.platform.error.ProblemDetails;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import java.util.List;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los errores de negocio a respuestas RFC 9457. Tiene prioridad sobre el manejador generico del
 * chassis.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ClienteExceptionHandler {

    private static final String TITULO_CONFLICTO = "Conflicto";

    /**
     * Errores de negocio. El {@code switch} sobre la jerarquia sellada es exhaustivo: un error nuevo sin
     * mapear no compila.
     *
     * @param ex error de negocio
     * @return problema con el estado HTTP correspondiente
     */
    @ExceptionHandler(ClienteDomainException.class)
    public ResponseEntity<ProblemDetail> handleDominio(ClienteDomainException ex) {
        Mapeo mapeo = switch (ex) {
            case ClienteNoEncontradoException noEncontrado -> new Mapeo(HttpStatus.NOT_FOUND, "No encontrado");
            case IdentificacionDuplicadaException duplicada -> new Mapeo(HttpStatus.CONFLICT, TITULO_CONFLICTO);
            case DatoInvalidoException invalido -> new Mapeo(HttpStatus.BAD_REQUEST, "Solicitud invalida");
            case CredencialesInvalidasException credenciales -> new Mapeo(HttpStatus.UNAUTHORIZED, "No autenticado");
            case OperacionNoPermitidaException noPermitida -> new Mapeo(HttpStatus.FORBIDDEN, "Operacion no permitida");
            case VersionDesactualizadaException version ->
                new Mapeo(HttpStatus.PRECONDITION_FAILED, "Version desactualizada");
        };
        HttpStatus status = mapeo.status();
        ProblemDetail problem = ProblemDetails.of(status, ex.getCodigo(), mapeo.titulo(), ex.getMessage());
        if (ex instanceof DatoInvalidoException invalido) {
            problem.setProperty(
                    ProblemDetails.ERRORS, List.of(Map.of("campo", invalido.getCampo(), "mensaje", ex.getMessage())));
        }
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.status(status);
        if (status == HttpStatus.UNAUTHORIZED) {
            respuesta.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return respuesta.body(problem);
    }

    /**
     * Dos operaciones modificaron el mismo cliente al mismo tiempo.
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
                "El cliente fue modificado al mismo tiempo por otra operacion. Reintente");
    }

    /**
     * Violacion de una restriccion de la base de datos (por ejemplo, identificacion registrada en paralelo).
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
     * Limite de frecuencia superado.
     *
     * @param ex rechazo del rate limiter
     * @return problema 429 con {@code Retry-After}
     */
    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<ProblemDetail> handleRateLimit(RequestNotPermitted ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(ProblemDetails.of(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "DEMASIADAS_SOLICITUDES",
                        "Demasiadas solicitudes",
                        "Intente nuevamente en unos segundos"));
    }

    private record Mapeo(HttpStatus status, String titulo) {}
}
