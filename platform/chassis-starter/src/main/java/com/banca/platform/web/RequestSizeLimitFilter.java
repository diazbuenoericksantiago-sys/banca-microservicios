package com.banca.platform.web;

import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.error.ProblemDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rechaza con HTTP 413 las peticiones cuyo cuerpo declarado supera el limite configurado.
 *
 * <p>Complementa el limite del proxy de borde (Nginx/ALB): protege la memoria del servicio frente a cargas
 * abusivas aunque la peticion llegue sin pasar por el proxy.
 */
public class RequestSizeLimitFilter extends OncePerRequestFilter implements Ordered {

    private final long maxBodyBytes;
    private final ProblemDetailWriter writer;

    /**
     * Crea el filtro.
     *
     * @param maxBodyBytes tamano maximo permitido en bytes
     * @param writer escritor de respuestas de error
     */
    public RequestSizeLimitFilter(long maxBodyBytes, ProblemDetailWriter writer) {
        this.maxBodyBytes = maxBodyBytes;
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > maxBodyBytes) {
            writer.write(
                    response,
                    ProblemDetails.of(
                            HttpStatus.CONTENT_TOO_LARGE,
                            ErrorCodes.CARGA_DEMASIADO_GRANDE,
                            "Carga demasiado grande",
                            "El cuerpo de la peticion supera el tamano maximo permitido"));
            return;
        }
        chain.doFilter(request, response);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
