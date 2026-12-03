package com.banca.cliente.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.intuit.karate.Results;
import com.intuit.karate.Runner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Pruebas de aceptacion en Karate contra la aplicacion levantada (mismo contexto que las de integracion). */
class KarateIT extends IntegracionBase {

    @Test
    @DisplayName("escenarios de aceptacion de clientes")
    void escenariosDeAceptacion() {
        Results resultados = Runner.path("classpath:karate")
                .systemProperty("baseUrl", "http://localhost:" + puerto)
                .systemProperty("adminUsuario", ADMIN)
                .systemProperty("adminClave", CLAVE_ADMIN)
                .outputCucumberJson(false)
                .parallel(1);

        assertThat(resultados.getFailCount()).as(resultados.getErrorMessages()).isZero();
        assertThat(resultados.getScenariosPassed()).isPositive();
    }
}
