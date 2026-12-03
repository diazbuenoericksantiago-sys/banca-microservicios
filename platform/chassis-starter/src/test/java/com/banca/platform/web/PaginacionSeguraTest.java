package com.banca.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.SolicitudInvalidaException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PaginacionSeguraTest {

    private static final Set<String> PERMITIDAS = Set.of("nombre", "fecha");

    @Test
    void aceptaOrdenamientoPorPropiedadesPermitidas() {
        Pageable pedido = PageRequest.of(1, 20, Sort.by("nombre").descending());

        Pageable seguro = PaginacionSegura.validar(pedido, PERMITIDAS, 100);

        assertThat(seguro.getPageNumber()).isEqualTo(1);
        assertThat(seguro.getPageSize()).isEqualTo(20);
        assertThat(seguro.getSort()).isEqualTo(Sort.by("nombre").descending());
    }

    @Test
    void rechazaOrdenamientoArbitrarioParaEvitarInyeccion() {
        Pageable pedido = PageRequest.of(0, 10, Sort.by("contrasena; DROP TABLE cliente"));

        assertThatThrownBy(() -> PaginacionSegura.validar(pedido, PERMITIDAS, 100))
                .isInstanceOf(SolicitudInvalidaException.class)
                .extracting(e -> ((SolicitudInvalidaException) e).getCode())
                .isEqualTo(ErrorCodes.SOLICITUD_INVALIDA);
    }

    @Test
    void acotaElTamanoDePaginaAlMaximoPermitido() {
        Pageable seguro = PaginacionSegura.validar(PageRequest.of(0, 5000), PERMITIDAS, 100);

        assertThat(seguro.getPageSize()).isEqualTo(100);
    }
}
