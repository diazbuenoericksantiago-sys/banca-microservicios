package com.banca.platform.crypto;

import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.error.ProblemDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * Cifrado opcional de peticiones y respuestas con JWE ("encriptacion de peticiones").
 *
 * <ul>
 *   <li>Si la peticion llega con {@code Content-Type: application/jose}, el cuerpo (JWE compacto) se descifra y
 *       los controladores lo reciben como JSON.
 *   <li>Si el cliente envia {@code Accept: application/jose} y su llave publica en {@code X-Client-Jwk}, la
 *       respuesta JSON se cifra para ese cliente.
 * </ul>
 *
 * <p>Sin esos encabezados la API funciona en claro (sobre TLS), lo que permite probarla con Postman.
 */
public class JweFilter extends OncePerRequestFilter implements Ordered {

    /** Tipo de contenido de un JWE compacto. */
    public static final String APPLICATION_JOSE = "application/jose";
    /** Encabezado con la llave publica (JWK) del cliente para cifrar la respuesta. */
    public static final String CLIENT_JWK_HEADER = "X-Client-Jwk";

    private final JweService jweService;
    private final ProblemDetailWriter writer;

    /**
     * Crea el filtro.
     *
     * @param jweService servicio de cifrado
     * @param writer escritor de respuestas de error
     */
    public JweFilter(JweService jweService, ProblemDetailWriter writer) {
        this.jweService = jweService;
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean entradaCifrada = esJose(request.getContentType());
        boolean salidaCifrada = esJose(request.getHeader(HttpHeaders.ACCEPT));
        if (!entradaCifrada && !salidaCifrada) {
            chain.doFilter(request, response);
            return;
        }
        try {
            byte[] cuerpo = entradaCifrada
                    ? jweService.descifrar(new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
                    : null;
            HttpServletRequest peticion = new JweRequestWrapper(request, cuerpo, salidaCifrada);
            if (!salidaCifrada) {
                chain.doFilter(peticion, response);
                return;
            }
            RSAPublicKey llaveCliente = jweService.llavePublicaCliente(request.getHeader(CLIENT_JWK_HEADER));
            ContentCachingResponseWrapper respuesta = new ContentCachingResponseWrapper(response);
            chain.doFilter(peticion, respuesta);
            byte[] cifrada = jweService
                    .cifrar(respuesta.getContentAsByteArray(), llaveCliente)
                    .getBytes(StandardCharsets.US_ASCII);
            response.setContentType(APPLICATION_JOSE);
            response.setContentLength(cifrada.length);
            response.getOutputStream().write(cifrada);
        } catch (JweException e) {
            writer.write(
                    response,
                    ProblemDetails.of(
                            HttpStatus.BAD_REQUEST, ErrorCodes.JWE_INVALIDO, "Cifrado invalido", e.getMessage()));
        }
    }

    private static boolean esJose(String headerValue) {
        return headerValue != null
                && headerValue.toLowerCase(java.util.Locale.ROOT).contains(APPLICATION_JOSE);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }
}
