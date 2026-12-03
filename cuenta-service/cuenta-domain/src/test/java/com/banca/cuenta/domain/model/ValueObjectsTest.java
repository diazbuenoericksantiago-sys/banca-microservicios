package com.banca.cuenta.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ValueObjectsTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");

    @Test
    void dineroNormalizaLaEscalaYOpera() {
        Dinero monto = Dinero.de("monto", new BigDecimal("575"));

        assertThat(monto.valor()).isEqualByComparingTo("575.00");
        assertThat(monto.valor().scale()).isEqualTo(2);
        assertThat(monto.negar()).isEqualTo(Dinero.de("-575"));
        assertThat(monto.negar().absoluto()).isEqualTo(monto);
        assertThat(monto.sumar(Dinero.de("0.50"))).hasToString("575.50");
        assertThat(Dinero.de("600.50").legible()).isEqualTo("600.5");
        assertThat(monto.compareTo(Dinero.CERO)).isPositive();
        assertThat(monto.esPositivo()).isTrue();
        assertThat(monto.esNegativo()).isFalse();
        assertThat(Dinero.CERO.esCero()).isTrue();
    }

    @Test
    void dineroRechazaValoresFueraDeRegla() {
        assertThatThrownBy(() -> Dinero.de("saldoInicial", null))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("es obligatorio");
        assertThatThrownBy(() -> Dinero.de("10.001")).hasMessageContaining("2 decimales");
        assertThatThrownBy(() -> Dinero.de("100000000000000000")).hasMessageContaining("maximo");
        assertThat(Dinero.de("10.100")).isEqualTo(Dinero.de("10.1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "123456789012345678901", "47875A", "478758' OR '1'='1", " 478758"})
    @NullAndEmptySource
    void numeroDeCuentaSoloAceptaDigitos(String invalido) {
        assertThat(NumeroCuenta.esValido(invalido)).isFalse();
        assertThatThrownBy(() -> new NumeroCuenta(invalido)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void numeroDeCuentaSeEnmascaraEnTexto() {
        assertThat(new NumeroCuenta("478758")).hasToString("**8758");
        assertThat(new NumeroCuenta("478758").valor()).isEqualTo("478758");
    }

    @Test
    void identificadores() {
        UUID uuid = UUID.randomUUID();

        assertThat(ClienteId.de(uuid.toString()).valor()).isEqualTo(uuid);
        assertThat(ClienteId.de(uuid.toString())).hasToString(uuid.toString());
        assertThatThrownBy(() -> ClienteId.de("1 OR 1=1")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> ClienteId.de(null)).isInstanceOf(DatoInvalidoException.class);
        assertThat(MovimientoId.de(uuid.toString())).hasToString(uuid.toString());
        assertThat(MovimientoId.nuevo()).isNotEqualTo(MovimientoId.nuevo());
        assertThatThrownBy(() -> MovimientoId.de("../etc/passwd")).isInstanceOf(MovimientoNoEncontradoException.class);
        assertThatThrownBy(() -> MovimientoId.de(null)).isInstanceOf(MovimientoNoEncontradoException.class);
    }

    @Test
    void tiposDeCuentaSinDistinguirMayusculas() {
        assertThat(TipoCuenta.desde("Ahorros")).isEqualTo(TipoCuenta.AHORROS);
        assertThat(TipoCuenta.desde(" corriente ")).isEqualTo(TipoCuenta.CORRIENTE);
        assertThat(TipoCuenta.CORRIENTE.etiqueta()).isEqualTo("Corriente");
        assertThatThrownBy(() -> TipoCuenta.desde("Plazo fijo")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> TipoCuenta.desde(null)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void tipoDeMovimientoPorSigno() {
        assertThat(TipoMovimiento.de(Dinero.de("1"))).isEqualTo(TipoMovimiento.DEPOSITO);
        assertThat(TipoMovimiento.de(Dinero.de("-1"))).isEqualTo(TipoMovimiento.RETIRO);
        assertThat(TipoMovimiento.RETIRO.etiqueta()).isEqualTo("Retiro");
    }

    @Test
    void descripcionPorListaBlanca() {
        assertThat(Descripcion.validar(null)).isNull();
        assertThat(Descripcion.validar("  Pago   luz (enero) #12 ")).isEqualTo("Pago luz (enero) #12");
        assertThatThrownBy(() -> Descripcion.validar("<script>")).isInstanceOf(DatoInvalidoException.class);
        assertThat(Descripcion.validar("a\r\nb: c")).isEqualTo("a b: c");
        assertThatThrownBy(() -> Descripcion.validar("x".repeat(201))).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void movimientoSoloPermiteEditarLaDescripcion() {
        Movimiento movimiento = Movimiento.reconstituir(
                MovimientoId.nuevo(),
                new NumeroCuenta("478758"),
                AHORA,
                Dinero.de("-575"),
                Dinero.de("1425"),
                "Retiro de 575",
                null);

        movimiento.cambiarDescripcion("Retiro en cajero");

        assertThat(movimiento.getDescripcion()).isEqualTo("Retiro en cajero");
        assertThat(movimiento.toString()).contains("**8758", "RETIRO").doesNotContain("478758");
        assertThatThrownBy(() -> movimiento.cambiarDescripcion(null)).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> movimiento.cambiarDescripcion("';--")).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void snapshotDelCliente() {
        ClienteId id = new ClienteId(UUID.randomUUID());
        ClienteSnapshot activo = new ClienteSnapshot(id, "Jose Lema", true, false, 3);

        assertThat(activo.puedeAbrirCuentas()).isTrue();
        assertThat(new ClienteSnapshot(id, "Jose Lema", false, false, 4).puedeAbrirCuentas())
                .isFalse();
        assertThat(new ClienteSnapshot(id, "Jose Lema", false, true, 5).puedeAbrirCuentas())
                .isFalse();
        assertThat(activo.esAnteriorA(4)).isTrue();
        assertThat(activo.esAnteriorA(3)).isFalse();
        assertThat(activo.toString()).doesNotContain("Jose");
        assertThatThrownBy(() -> new ClienteSnapshot(id, null, true, false, 0))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void auditoriaExigeFechas() {
        assertThat(Auditoria.nueva(AHORA).version()).isZero();
        assertThatThrownBy(() -> new Auditoria(null, AHORA, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Auditoria(AHORA, null, 0)).isInstanceOf(NullPointerException.class);
    }
}
