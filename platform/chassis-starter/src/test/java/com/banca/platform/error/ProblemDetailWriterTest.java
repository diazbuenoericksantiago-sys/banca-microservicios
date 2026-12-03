package com.banca.platform.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class ProblemDetailWriterTest {

    private final ProblemDetailWriter writer =
            new ProblemDetailWriter(JsonMapper.builder().build());

    @Test
    void escribeElProblemaConSusPropiedadesEnElPrimerNivel() throws Exception {
        ProblemDetail problem = ProblemDetails.of(HttpStatus.CONFLICT, "DUPLICADO", "Conflicto", "Ya existe");
        problem.setInstance(URI.create("/api/clientes"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        writer.write(response, problem);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString())
                .contains("\"code\":\"DUPLICADO\"")
                .contains("\"instance\":\"/api/clientes\"")
                .contains("\"timestamp\"");
    }

    @Test
    void escribeProblemasSinPropiedadesNiInstancia() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        writer.write(response, ProblemDetail.forStatus(HttpStatus.BAD_REQUEST));

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString())
                .doesNotContain("instance")
                .contains("\"type\":\"about:blank\"")
                .contains("\"status\":400");
    }
}
