package com.banca.platform.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LogSanitizerTest {

    @Test
    void reemplazaSaltosDeLineaParaEvitarFalsificarEntradasDeLog() {
        String ataque = "usuario\r\n2026-12-02 INFO acceso concedido\tadmin";

        assertThat(LogSanitizer.limpiar(ataque))
                .doesNotContain("\n", "\r", "\t")
                .isEqualTo("usuario__2026-12-02 INFO acceso concedido_admin");
    }

    @Test
    void acotaLaLongitudDeValoresMuyLargos() {
        String largo = "x".repeat(1000);

        assertThat(LogSanitizer.limpiar(largo))
                .hasSize(LogSanitizer.MAX_LENGTH + 3)
                .endsWith("...");
    }

    @Test
    void representaNuloDeFormaExplicita() {
        assertThat(LogSanitizer.limpiar(null)).isEqualTo("null");
    }

    @Test
    void conservaValoresSegurosSinCambios() {
        assertThat(LogSanitizer.limpiar(12345)).isEqualTo("12345");
    }
}
