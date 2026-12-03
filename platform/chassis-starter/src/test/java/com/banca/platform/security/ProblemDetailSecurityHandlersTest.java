package com.banca.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.ProblemDetailWriter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import tools.jackson.databind.json.JsonMapper;

class ProblemDetailSecurityHandlersTest {

    private final ProblemDetailSecurityHandlers handlers = new ProblemDetailSecurityHandlers(
            new ProblemDetailWriter(JsonMapper.builder().build()));

    @Test
    void sinAutenticacionResponde401ConDesafioBearer() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        handlers.commence(new MockHttpServletRequest(), response, new BadCredentialsException("token invalido"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertThat(response.getContentAsString())
                .contains(ErrorCodes.NO_AUTENTICADO)
                .doesNotContain("token invalido");
    }

    @Test
    void sinPermisosResponde403() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        handlers.handle(new MockHttpServletRequest(), response, new AccessDeniedException("no"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains(ErrorCodes.ACCESO_DENEGADO);
    }
}
