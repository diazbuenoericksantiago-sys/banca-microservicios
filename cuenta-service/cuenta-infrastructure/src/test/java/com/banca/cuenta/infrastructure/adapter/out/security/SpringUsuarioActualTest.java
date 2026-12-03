package com.banca.cuenta.infrastructure.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class SpringUsuarioActualTest {

    private final SpringUsuarioActual usuarioActual = new SpringUsuarioActual();

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void elUsuarioActualSeTomaDelContextoDeSeguridad() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("operador-1", null, "ROLE_ADMIN"));

        assertThat(usuarioActual.sujeto()).isEqualTo("operador-1");
        assertThat(usuarioActual.esAdmin()).isTrue();
    }

    @Test
    void unClienteNoEsAdministradorYSinAutenticacionNoHaySujeto() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("cliente-1", null, "ROLE_CLIENTE"));
        assertThat(usuarioActual.esAdmin()).isFalse();

        SecurityContextHolder.clearContext();
        assertThat(usuarioActual.sujeto()).isEmpty();
        assertThat(usuarioActual.esAdmin()).isFalse();
    }
}
