package com.banca.platform.masking;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.json.JsonMapper;

class EnmascaradorTest {

    @Test
    void dejaVisiblesSoloLosUltimosCaracteres() {
        assertThat(Enmascarador.ultimos("1712345678", 4)).isEqualTo("******5678");
    }

    @Test
    void enmascaraPorCompletoValoresMasCortosQueLaParteVisible() {
        assertThat(Enmascarador.ultimos("123", 4)).isEqualTo("***");
    }

    @Test
    void devuelveNuloSiNoHayValor() {
        assertThat(Enmascarador.ultimos(null, 4)).isNull();
    }

    record ClienteVista(
            @JsonSerialize(using = SensibleSerializers.Identificacion.class)
            String identificacion,

            @JsonSerialize(using = SensibleSerializers.Telefono.class)
            String telefono,

            String nombre) {}

    @Test
    void serializaLosDatosSensiblesEnmascaradosEnLasRespuestas() {
        String json = JsonMapper.builder()
                .build()
                .writeValueAsString(new ClienteVista("1712345678", "098254785", "Jose Lema"));

        assertThat(json)
                .contains("\"identificacion\":\"******5678\"")
                .contains("\"telefono\":\"******785\"")
                .contains("\"nombre\":\"Jose Lema\"")
                .doesNotContain("1712345678", "098254785");
    }
}
