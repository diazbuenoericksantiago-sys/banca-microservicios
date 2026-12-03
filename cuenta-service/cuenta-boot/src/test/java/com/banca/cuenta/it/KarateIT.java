package com.banca.cuenta.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.intuit.karate.Results;
import com.intuit.karate.Runner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de aceptacion en Karate contra la aplicacion levantada. Los clientes de los casos de uso llegan antes por
 * eventos, igual que en produccion; los tokens los emite {@link Tokens}.
 */
class KarateIT extends IntegracionBase {

    @Test
    @DisplayName("escenarios de aceptacion de cuentas, movimientos y reportes")
    void escenariosDeAceptacion() {
        Results resultados = Runner.path("classpath:karate")
                .systemProperty("baseUrl", "http://localhost:" + puerto)
                .systemProperty("joseLema", clienteSincronizado("Jose Lema"))
                .systemProperty("marianelaMontalvo", clienteSincronizado("Marianela Montalvo"))
                .systemProperty("juanOsorio", clienteSincronizado("Juan Osorio"))
                .outputCucumberJson(false)
                .parallel(1);

        assertThat(resultados.getFailCount()).as(resultados.getErrorMessages()).isZero();
        assertThat(resultados.getScenariosPassed()).isPositive();
    }
}
