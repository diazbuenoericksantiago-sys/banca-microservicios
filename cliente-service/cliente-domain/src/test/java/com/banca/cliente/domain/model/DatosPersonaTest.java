package com.banca.cliente.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DatosPersonaTest {

    private static final Identificacion ID = new Identificacion("1000000001");
    private static final Telefono TEL = new Telefono("098254785");

    @Test
    void normalizaEspaciosYAceptaLosDatosDelEnunciado() {
        DatosPersona datos =
                new DatosPersona("  Marianela   Montalvo ", Genero.FEMENINO, 18, ID, "Amazonas y NNUU", TEL);

        assertThat(datos.nombre()).isEqualTo("Marianela Montalvo");
        assertThat(new DatosPersona("Juan Osorio", Genero.MASCULINO, 120, ID, "13 junio y Equinoccial", TEL)
                        .direccion())
                .isEqualTo("13 junio y Equinoccial");
    }

    static Stream<Arguments> datosInvalidos() {
        return Stream.of(
                Arguments.of(null, Genero.OTRO, 30, ID, "Quito", TEL, "nombre"),
                Arguments.of("J", Genero.OTRO, 30, ID, "Quito", TEL, "nombre"),
                Arguments.of("Robert'); DROP TABLE cliente;--", Genero.OTRO, 30, ID, "Quito", TEL, "nombre"),
                Arguments.of("<script>alert(1)</script>", Genero.OTRO, 30, ID, "Quito", TEL, "nombre"),
                Arguments.of("Jose Lema", null, 30, ID, "Quito", TEL, "genero"),
                Arguments.of("Jose Lema", Genero.OTRO, 17, ID, "Quito", TEL, "edad"),
                Arguments.of("Jose Lema", Genero.OTRO, 121, ID, "Quito", TEL, "edad"),
                Arguments.of("Jose Lema", Genero.OTRO, 30, null, "Quito", TEL, "identificacion"),
                Arguments.of("Jose Lema", Genero.OTRO, 30, ID, null, TEL, "direccion"),
                Arguments.of("Jose Lema", Genero.OTRO, 30, ID, "Qu", TEL, "direccion"),
                Arguments.of("Jose Lema", Genero.OTRO, 30, ID, "Quito\r\nSet-Cookie: x", TEL, "direccion"),
                Arguments.of("Jose Lema", Genero.OTRO, 30, ID, "Quito; rm -rf /", TEL, "direccion"),
                Arguments.of("Jose Lema", Genero.OTRO, 30, ID, "Quito", null, "telefono"));
    }

    @ParameterizedTest
    @MethodSource("datosInvalidos")
    void rechazaDatosQueNoCumplenLaListaBlanca(
            String nombre,
            Genero genero,
            int edad,
            Identificacion identificacion,
            String direccion,
            Telefono telefono,
            String campo) {
        assertThatThrownBy(() -> new DatosPersona(nombre, genero, edad, identificacion, direccion, telefono))
                .isInstanceOfSatisfying(DatoInvalidoException.class, e -> {
                    assertThat(e.getCampo()).isEqualTo(campo);
                    assertThat(e.getCodigo()).isEqualTo("DATO_INVALIDO");
                });
    }

    @Test
    void laIdentificacionDeUnaPersonaNoPuedeModificarse() {
        Persona persona = new Persona(Fixtures.joseLema()) {};
        DatosPersona otraIdentificacion = new DatosPersona(
                "Jose Lema", Genero.MASCULINO, 35, new Identificacion("2000000002"), "Otavalo sn y principal", TEL);

        assertThatThrownBy(() -> persona.reemplazarDatos(otraIdentificacion))
                .isInstanceOfSatisfying(
                        DatoInvalidoException.class,
                        e -> assertThat(e.getCampo()).isEqualTo("identificacion"));
    }
}
