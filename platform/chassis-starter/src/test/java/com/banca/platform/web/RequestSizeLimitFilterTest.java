package com.banca.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.banca.platform.error.ProblemDetailWriter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class RequestSizeLimitFilterTest {

    private final RequestSizeLimitFilter filter = new RequestSizeLimitFilter(
            10, new ProblemDetailWriter(JsonMapper.builder().build()));

    @Test
    void rechazaCuerposQueSuperanElLimite() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/x");
        request.setContent("01234567890123456789".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString()).contains("\"code\":\"CARGA_DEMASIADO_GRANDE\"");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void dejaPasarCuerposDentroDelLimite() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/x");
        request.setContent("{}".getBytes());
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(filter.getOrder()).isGreaterThan(Integer.MIN_VALUE);
    }
}
