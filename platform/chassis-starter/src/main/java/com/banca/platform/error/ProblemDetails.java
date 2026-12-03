package com.banca.platform.error;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * Fabrica de respuestas de error con formato RFC 9457 ({@link ProblemDetail}).
 *
 * <p>Todas las respuestas incluyen un {@code code} estable para clientes, la marca de tiempo y el identificador
 * de correlacion de la peticion. Nunca se refleja el input del usuario en el mensaje (evita inyeccion de
 * contenido y fuga de datos).
 */
public final class ProblemDetails {

    /** Propiedad con el codigo de error de negocio/tecnico. */
    public static final String CODE = "code";
    /** Propiedad con la fecha y hora del error. */
    public static final String TIMESTAMP = "timestamp";
    /** Propiedad con el identificador de correlacion. */
    public static final String CORRELATION_ID = "correlationId";
    /** Propiedad con el detalle de errores de validacion. */
    public static final String ERRORS = "errors";
    /** Clave MDC del identificador de correlacion. */
    public static final String MDC_CORRELATION_ID = "correlationId";

    private ProblemDetails() {}

    /**
     * Crea un {@link ProblemDetail} enriquecido.
     *
     * @param status estado HTTP
     * @param code codigo estable del error
     * @param title titulo corto
     * @param detail detalle legible (sin datos del usuario)
     * @return el problema construido
     */
    public static ProblemDetail of(HttpStatusCode status, String code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("about:blank"));
        problem.setProperty(CODE, code);
        problem.setProperty(TIMESTAMP, Instant.now().toString());
        String correlationId = MDC.get(MDC_CORRELATION_ID);
        if (correlationId != null) {
            problem.setProperty(CORRELATION_ID, correlationId);
        }
        return problem;
    }

    /**
     * Crea un problema de validacion con la lista de campos invalidos.
     *
     * @param errors errores por campo ({@code campo} y {@code mensaje})
     * @return el problema construido con estado 400
     */
    public static ProblemDetail validation(List<Map<String, String>> errors) {
        ProblemDetail problem = of(
                HttpStatus.BAD_REQUEST,
                ErrorCodes.VALIDACION,
                "Solicitud invalida",
                "Uno o mas campos no cumplen las reglas de validacion");
        problem.setProperty(ERRORS, errors);
        return problem;
    }
}
