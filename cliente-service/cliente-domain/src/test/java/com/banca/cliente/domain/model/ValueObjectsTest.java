package com.banca.cliente.domain.model;

import static com.banca.cliente.domain.model.Fixtures.AHORA;
import static com.banca.cliente.domain.model.Fixtures.HASHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ValueObjectsTest {

    @ParameterizedTest
    @ValueSource(strings = {"1000000001", "1790011001001"})
    void identificacionAceptaCedulaYRuc(String valor) {
        assertThat(new Identificacion(valor).valor()).isEqualTo(valor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "12345678901", "1000000001' OR '1'='1", "10000000a1", "1000000001\r\n"})
    void identificacionRechazaFormatosYCargasMaliciosasSinReflejarlas(String valor) {
        assertThatThrownBy(() -> new Identificacion(valor))
                .isInstanceOfSatisfying(
                        DatoInvalidoException.class,
                        e -> assertThat(e.getCampo()).isEqualTo("identificacion"))
                .hasMessageNotContaining(valor);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void identificacionEsObligatoria(String valor) {
        assertThatThrownBy(() -> new Identificacion(valor)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void identificacionYTelefonoSeEnmascaranAlImprimirse() {
        assertThat(new Identificacion("1000000001")).hasToString("******0001");
        assertThat(new Telefono("098254785")).hasToString("******785");
    }

    @ParameterizedTest
    @ValueSource(strings = {"098254785", "+593982547850", "2345678"})
    void telefonoAceptaFormatosValidos(String valor) {
        assertThat(new Telefono(valor).valor()).isEqualTo(valor);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"123456", "1234567890123456", "09-825-4785", "098<script>"})
    void telefonoRechazaFormatosInvalidos(String valor) {
        assertThatThrownBy(() -> new Telefono(valor)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void clienteIdSeInterpretaSinReflejarTextoInvalido() {
        UUID uuid = UUID.randomUUID();

        assertThat(ClienteId.de(uuid.toString())).isEqualTo(new ClienteId(uuid));
        assertThat(ClienteId.de(uuid.toString())).hasToString(uuid.toString());
        assertThat(ClienteId.nuevo()).isNotEqualTo(ClienteId.nuevo());
        assertThatThrownBy(() -> ClienteId.de("1 OR 1=1")).isInstanceOf(ClienteNoEncontradoException.class);
        assertThatThrownBy(() -> ClienteId.de(null)).isInstanceOf(ClienteNoEncontradoException.class);
        assertThatThrownBy(() -> new ClienteId(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void mascaraToleraValoresNulosYCortos() {
        assertThat(Mascara.ultimos(null, 4)).isNull();
        assertThat(Mascara.ultimos("12", 4)).isEqualTo("12");
    }

    @Test
    void politicaDeContrasenaAplicaMinimoYMaximoDeBcrypt() {
        PoliticaContrasena politica = new PoliticaContrasena(4);

        assertThatNoException().isThrownBy(() -> politica.validar("1234"));
        assertThatThrownBy(() -> politica.validar("123")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> politica.validar(null)).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> politica.validar("     ")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> politica.validar("ñ".repeat(37))).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> new PoliticaContrasena(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PoliticaContrasena(73)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void intentosDeAccesoNoPuedenSerNegativos() {
        assertThatThrownBy(() -> new IntentosAcceso(-1, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void intentosDeAccesoConservanElBloqueoPrevioMientrasNoSeAlcanzaElMaximo() {
        IntentosAcceso intentos = new IntentosAcceso(1, AHORA.minusSeconds(1)).registrarFallo(AHORA);

        assertThat(intentos.fallidos()).isEqualTo(2);
        assertThat(intentos.bloqueado(AHORA)).isFalse();
    }

    @Test
    void credencialNoExponeElHashYRechazaContrasenaNula() {
        Credencial credencial = Credencial.nueva("hash:1234");

        assertThat(credencial.toString()).doesNotContain("hash:1234");
        assertThat(credencial.verificar(null, HASHER, AHORA).exitosa()).isFalse();
        assertThat(new CambiosCliente(null, null, null, null, null, null, "hash:x").toString())
                .doesNotContain("hash:x");
        assertThat(new CambiosCliente(null, null, null, null, null, null, null).toString())
                .contains("sin cambio");
    }

    @Test
    void cambiosDeContactoSeDistinguenDeCambiosAdministrativos() {
        assertThat(new CambiosCliente(null, null, null, "Calle 1", null, null, "h").soloDatosDeContacto())
                .isTrue();
        assertThat(new CambiosCliente("Nombre", null, null, null, null, null, null).soloDatosDeContacto())
                .isFalse();
        assertThat(new CambiosCliente(null, Genero.OTRO, null, null, null, null, null).soloDatosDeContacto())
                .isFalse();
        assertThat(new CambiosCliente(null, null, 30, null, null, null, null).soloDatosDeContacto())
                .isFalse();
        assertThat(new CambiosCliente(null, null, null, null, null, false, null).soloDatosDeContacto())
                .isFalse();
    }
}
