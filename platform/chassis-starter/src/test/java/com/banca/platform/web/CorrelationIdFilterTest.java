package com.banca.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.banca.platform.error.ProblemDetails;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void propagaUnIdentificadorValidoRecibido() throws Exception {
        String id = "3f2b8c1e-7d4a-4f6b-9c2d-1a2b3c4d5e6f";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, id);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> enMdc = new AtomicReference<>();

        filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                enMdc.set(MDC.get(ProblemDetails.MDC_CORRELATION_ID));
            }
        });

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(id);
        assertThat(enMdc.get()).isEqualTo(id);
        assertThat(MDC.get(ProblemDetails.MDC_CORRELATION_ID)).isNull();
    }

    @Test
    void reemplazaValoresNoUuidParaEvitarInyeccionDeCabeceras() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, "abc\r\nSet-Cookie: x=1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(CorrelationIdFilter.HEADER))
                .matches("^[0-9a-f-]{36}$")
                .doesNotContain("Set-Cookie");
    }

    @Test
    void generaUnIdentificadorCuandoNoSeEnvia() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, new MockFilterChain());

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).matches("^[0-9a-f-]{36}$");
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }
}
