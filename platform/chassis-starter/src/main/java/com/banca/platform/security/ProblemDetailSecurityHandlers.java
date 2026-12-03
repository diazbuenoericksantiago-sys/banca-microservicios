package com.banca.platform.security;

import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.error.ProblemDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Respuestas 401/403 de Spring Security con formato RFC 9457, coherentes con el resto de errores de la API.
 */
public class ProblemDetailSecurityHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ProblemDetailWriter writer;

    /**
     * Crea los manejadores.
     *
     * @param writer escritor de respuestas de error
     */
    public ProblemDetailSecurityHandlers(ProblemDetailWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        writer.write(
                response,
                ProblemDetails.of(
                        HttpStatus.UNAUTHORIZED,
                        ErrorCodes.NO_AUTENTICADO,
                        "No autenticado",
                        "Se requiere un token de acceso valido"));
    }

    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException {
        writer.write(
                response,
                ProblemDetails.of(
                        HttpStatus.FORBIDDEN,
                        ErrorCodes.ACCESO_DENEGADO,
                        "Acceso denegado",
                        "No tiene permisos para realizar esta operacion"));
    }
}
