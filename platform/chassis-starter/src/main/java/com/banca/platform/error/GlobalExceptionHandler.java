package com.banca.platform.error;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Manejo global de errores tecnicos con formato RFC 9457.
 *
 * <p>Tiene la menor precedencia: cada microservicio declara su propio {@code @RestControllerAdvice} para las
 * excepciones de dominio y este manejador atiende todo lo demas. Ningun mensaje refleja el valor enviado por el
 * cliente y los errores inesperados nunca exponen trazas.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String CAMPO = "campo";
    private static final String MENSAJE = "mensaje";

    /**
     * Errores de Bean Validation sobre el cuerpo de la peticion.
     *
     * @param ex excepcion de validacion
     * @return problema 400 con los campos invalidos
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleBodyValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .map(fe -> fieldError(fe.getField(), fe.getDefaultMessage()))
                .toList();
        return ProblemDetails.validation(errors);
    }

    /**
     * Errores de validacion de parametros de metodo ({@code @PathVariable}, {@code @RequestParam}).
     *
     * @param ex excepcion de validacion
     * @return problema 400 con los parametros invalidos
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleMethodValidation(HandlerMethodValidationException ex) {
        List<Map<String, String>> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error ->
                                fieldError(result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
                .toList();
        return ProblemDetails.validation(errors);
    }

    /**
     * Violaciones de restricciones lanzadas fuera de los controladores.
     *
     * @param ex excepcion de validacion
     * @return problema 400 con las propiedades invalidas
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
                .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .map(GlobalExceptionHandler::violation)
                .toList();
        return ProblemDetails.validation(errors);
    }

    /**
     * Cuerpo ilegible: JSON malformado, tipos incorrectos o propiedades desconocidas (evita mass assignment).
     *
     * @param ex excepcion de lectura
     * @return problema 400 sin reflejar el contenido recibido
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleNotReadable(HttpMessageNotReadableException ex) {
        return ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                ErrorCodes.SOLICITUD_INVALIDA,
                "Solicitud invalida",
                "El cuerpo de la peticion es invalido o contiene campos no permitidos");
    }

    /**
     * Falta un encabezado obligatorio.
     *
     * @param ex excepcion
     * @return problema 400
     */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException ex) {
        return ProblemDetails.validation(List.of(fieldError(ex.getHeaderName(), "es obligatorio")));
    }

    /**
     * Falta un parametro obligatorio.
     *
     * @param ex excepcion
     * @return problema 400
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail handleMissingParameter(MissingServletRequestParameterException ex) {
        return ProblemDetails.validation(List.of(fieldError(ex.getParameterName(), "es obligatorio")));
    }

    /**
     * Parametro con un tipo incorrecto (por ejemplo, una fecha mal formada).
     *
     * @param ex excepcion
     * @return problema 400 sin reflejar el valor recibido
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ProblemDetails.validation(List.of(fieldError(ex.getName(), "tiene un formato invalido")));
    }

    /**
     * Error tecnico de entrada detectado por el chassis (por ejemplo, ordenamiento no permitido).
     *
     * @param ex excepcion
     * @return problema 400
     */
    @ExceptionHandler(SolicitudInvalidaException.class)
    public ProblemDetail handleSolicitudInvalida(SolicitudInvalidaException ex) {
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, ex.getCode(), "Solicitud invalida", ex.getMessage());
    }

    /**
     * Ruta inexistente.
     *
     * @param ex excepcion
     * @return problema 404
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ProblemDetail handleNoResource(Exception ex) {
        return ProblemDetails.of(
                HttpStatus.NOT_FOUND, ErrorCodes.NO_ENCONTRADO, "No encontrado", "El recurso solicitado no existe");
    }

    /**
     * Metodo HTTP no soportado por la ruta.
     *
     * @param ex excepcion
     * @return problema 405
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return ProblemDetails.of(
                HttpStatus.METHOD_NOT_ALLOWED,
                ErrorCodes.METODO_NO_PERMITIDO,
                "Metodo no permitido",
                "El metodo HTTP no esta soportado para este recurso");
    }

    /**
     * Tipo de contenido no soportado.
     *
     * @param ex excepcion
     * @return problema 415
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ProblemDetail handleMediaType(HttpMediaTypeNotSupportedException ex) {
        return ProblemDetails.of(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                ErrorCodes.TIPO_CONTENIDO_NO_SOPORTADO,
                "Tipo de contenido no soportado",
                "Use application/json o application/jose");
    }

    /**
     * Acceso denegado por reglas de autorizacion.
     *
     * @param ex excepcion
     * @return problema 403
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return ProblemDetails.of(
                HttpStatus.FORBIDDEN,
                ErrorCodes.ACCESO_DENEGADO,
                "Acceso denegado",
                "No tiene permisos para realizar esta operacion");
    }

    /**
     * Cualquier error no previsto: se registra con su traza y se responde sin detalles internos.
     *
     * @param ex excepcion
     * @return problema 500
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        LOG.error("Error inesperado procesando la peticion", ex);
        return ProblemDetails.of(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ErrorCodes.ERROR_INTERNO,
                "Error interno",
                "Ocurrio un error inesperado. Use el correlationId para soporte");
    }

    private static Map<String, String> violation(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath().toString();
        String field = path.substring(path.lastIndexOf('.') + 1);
        return fieldError(field, violation.getMessage());
    }

    private static Map<String, String> fieldError(String field, String message) {
        Map<String, String> error = new LinkedHashMap<>();
        error.put(CAMPO, field);
        error.put(MENSAJE, message);
        return error;
    }
}
