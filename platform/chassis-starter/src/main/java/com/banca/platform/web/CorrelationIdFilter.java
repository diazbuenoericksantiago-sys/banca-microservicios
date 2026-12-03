package com.banca.platform.web;

import com.banca.platform.error.ProblemDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propaga un identificador de correlacion por peticion ({@code X-Correlation-Id}).
 *
 * <p>Solo se acepta un UUID; cualquier otro valor se descarta y se genera uno nuevo. Asi se evita la inyeccion de
 * cabeceras (response splitting) y de contenido en los logs.
 */
public class CorrelationIdFilter extends OncePerRequestFilter implements Ordered {

    /** Nombre del encabezado HTTP. */
    public static final String HEADER = "X-Correlation-Id";

    private static final Pattern UUID_PATTERN =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String correlationId =
                incoming != null && UUID_PATTERN.matcher(incoming).matches()
                        ? incoming
                        : UUID.randomUUID().toString();
        MDC.put(ProblemDetails.MDC_CORRELATION_ID, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(ProblemDetails.MDC_CORRELATION_ID);
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
