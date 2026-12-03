package com.banca.platform.error;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escribe un {@link ProblemDetail} directamente en la respuesta. Se usa desde filtros y manejadores de
 * seguridad, que se ejecutan fuera del ciclo de los {@code @RestControllerAdvice}.
 */
public class ProblemDetailWriter {

    private static final String ABOUT_BLANK = "about:blank";

    private final JsonMapper jsonMapper;

    /**
     * Crea el escritor.
     *
     * @param jsonMapper mapper JSON de la aplicacion
     */
    public ProblemDetailWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * Serializa el problema como {@code application/problem+json}.
     *
     * @param response respuesta HTTP
     * @param problem problema a escribir
     * @throws IOException si falla la escritura
     */
    public void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", problem.getType() != null ? problem.getType().toString() : ABOUT_BLANK);
        body.put("title", problem.getTitle());
        body.put("status", problem.getStatus());
        body.put("detail", problem.getDetail());
        if (problem.getInstance() != null) {
            body.put("instance", problem.getInstance().toString());
        }
        if (problem.getProperties() != null) {
            body.putAll(problem.getProperties());
        }
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
