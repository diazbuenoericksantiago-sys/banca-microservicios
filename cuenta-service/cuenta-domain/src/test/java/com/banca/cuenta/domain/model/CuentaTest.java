package com.banca.cuenta.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.domain.exception.CuentaInactivaException;
import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import com.banca.cuenta.domain.exception.SaldoNoDisponibleException;
import com.banca.cuenta.domain.exception.VersionDesactualizadaException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Cuenta")
class CuentaTest {

    private static final Instant APERTURA = Instant.parse("2022-02-01T13:00:00Z");
    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private static final ClienteId TITULAR = new ClienteId(UUID.fromString("6f1c2a9e-4b7d-4c1e-9a1f-3e2d1c0b9a87"));

    private static Cuenta cuenta(String numero, String saldoInicial, boolean estado) {
        return Cuenta.abrir(
                new NumeroCuenta(numero), TipoCuenta.AHORROS, Dinero.de(saldoInicial), estado, TITULAR, APERTURA);
    }

    @Nested
    @DisplayName("al abrirse")
    class Apertura {

        @Test
        @DisplayName("el saldo disponible arranca igual al saldo inicial")
        void saldoDisponibleIgualAlInicial() {
            Cuenta cuenta = cuenta("478758", "2000", true);

            assertThat(cuenta.getSaldoDisponible()).isEqualTo(Dinero.de("2000.00"));
            assertThat(cuenta.getSaldoInicial()).isEqualTo(Dinero.de("2000"));
            assertThat(cuenta.isEstado()).isTrue();
            assertThat(cuenta.perteneceA(TITULAR)).isTrue();
            assertThat(cuenta.getAuditoria().version()).isZero();
            assertThat(cuenta.getAuditoria().creadoEn()).isEqualTo(APERTURA);
        }

        @Test
        @DisplayName("rechaza un saldo inicial negativo")
        void rechazaSaldoInicialNegativo() {
            assertThatThrownBy(() -> cuenta("478758", "-1", true))
                    .isInstanceOf(DatoInvalidoException.class)
                    .extracting(e -> ((DatoInvalidoException) e).getCampo())
                    .isEqualTo("saldoInicial");
        }

        @Test
        @DisplayName("no expone el numero completo en su representacion textual")
        void toStringEnmascarado() {
            assertThat(cuenta("478758", "0", true)).hasToString("Cuenta[numero=**8758, tipo=AHORROS, estado=true]");
        }
    }

    @Nested
    @DisplayName("F2/F3 - al registrar movimientos")
    class Movimientos {

        @ParameterizedTest(name = "cuenta {0}: saldo {1} + ({2}) = {3}")
        @CsvSource({"478758, 2000, -575, 1425", "225487, 100, 600, 700", "495878, 0, 150, 150", "496825, 540, -540, 0"})
        @DisplayName("actualiza el saldo disponible como en los casos de uso del enunciado")
        void casosDeUso(String numero, String saldoInicial, String valor, String esperado) {
            Cuenta cuenta = cuenta(numero, saldoInicial, true);

            Movimiento movimiento = cuenta.registrarMovimiento(Dinero.de(valor), null, AHORA);

            assertThat(cuenta.getSaldoDisponible()).isEqualTo(Dinero.de(esperado));
            assertThat(cuenta.getSaldoInicial()).isEqualTo(Dinero.de(saldoInicial));
            assertThat(movimiento.getSaldo()).isEqualTo(Dinero.de(esperado));
            assertThat(movimiento.getValor()).isEqualTo(Dinero.de(valor));
            assertThat(movimiento.getFecha()).isEqualTo(AHORA);
            assertThat(movimiento.getNumeroCuenta()).isEqualTo(new NumeroCuenta(numero));
            assertThat(cuenta.getAuditoria().actualizadoEn()).isEqualTo(AHORA);
        }

        @Test
        @DisplayName("deriva el tipo y la descripcion del signo del valor")
        void derivaTipoYDescripcion() {
            Cuenta cuenta = cuenta("478758", "2000", true);

            Movimiento retiro = cuenta.registrarMovimiento(Dinero.de("-575"), null, AHORA);
            Movimiento deposito = cuenta.registrarMovimiento(Dinero.de("600.50"), "  Deposito   en ventanilla ", AHORA);

            assertThat(retiro.getTipo()).isEqualTo(TipoMovimiento.RETIRO);
            assertThat(retiro.getDescripcion()).isEqualTo("Retiro de 575");
            assertThat(deposito.getTipo()).isEqualTo(TipoMovimiento.DEPOSITO);
            assertThat(deposito.getDescripcion()).isEqualTo("Deposito en ventanilla");
            assertThat(retiro.esReverso()).isFalse();
        }

        @Test
        @DisplayName("sin saldo suficiente lanza 'Saldo no disponible' y no modifica la cuenta")
        void saldoNoDisponible() {
            Cuenta cuenta = cuenta("495878", "0", true);

            assertThatThrownBy(() -> cuenta.registrarMovimiento(Dinero.de("-0.01"), null, AHORA))
                    .isInstanceOf(SaldoNoDisponibleException.class)
                    .hasMessage("Saldo no disponible");
            assertThat(cuenta.getSaldoDisponible()).isEqualTo(Dinero.CERO);
            assertThat(cuenta.getAuditoria().actualizadoEn()).isEqualTo(APERTURA);
        }

        @Test
        @DisplayName("rechaza movimientos de valor cero")
        void rechazaValorCero() {
            Cuenta cuenta = cuenta("478758", "100", true);

            assertThatThrownBy(() -> cuenta.registrarMovimiento(Dinero.de("0.00"), null, AHORA))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessageContaining("distinto de cero");
        }

        @Test
        @DisplayName("una cuenta inactiva no admite movimientos")
        void cuentaInactiva() {
            Cuenta cuenta = cuenta("478758", "100", false);

            assertThatThrownBy(() -> cuenta.registrarMovimiento(Dinero.de("10"), null, AHORA))
                    .isInstanceOf(CuentaInactivaException.class);
        }

        @Test
        @DisplayName("valida la descripcion por lista blanca")
        void descripcionMaliciosa() {
            Cuenta cuenta = cuenta("478758", "100", true);

            assertThatThrownBy(() -> cuenta.registrarMovimiento(Dinero.de("10"), "x'; DROP TABLE cuenta;--", AHORA))
                    .isInstanceOf(DatoInvalidoException.class);
        }
    }

    @Nested
    @DisplayName("al revertir")
    class Reversos {

        @Test
        @DisplayName("un retiro se compensa con un deposito del mismo valor")
        void revierteUnRetiro() {
            Cuenta cuenta = cuenta("478758", "2000", true);
            Movimiento retiro = cuenta.registrarMovimiento(Dinero.de("-575"), null, AHORA);

            Movimiento reverso = cuenta.revertir(retiro, AHORA);

            assertThat(reverso.getValor()).isEqualTo(Dinero.de("575"));
            assertThat(reverso.getReversoDe()).isEqualTo(retiro.getMovimientoId());
            assertThat(reverso.esReverso()).isTrue();
            assertThat(reverso.getDescripcion()).startsWith("Reverso de ");
            assertThat(cuenta.getSaldoDisponible()).isEqualTo(Dinero.de("2000"));
        }

        @Test
        @DisplayName("revertir un deposito ya gastado tambien respeta la regla de saldo")
        void revertirDepositoGastado() {
            Cuenta cuenta = cuenta("225487", "0", true);
            Movimiento deposito = cuenta.registrarMovimiento(Dinero.de("600"), null, AHORA);
            cuenta.registrarMovimiento(Dinero.de("-500"), null, AHORA);

            assertThatThrownBy(() -> cuenta.revertir(deposito, AHORA)).isInstanceOf(SaldoNoDisponibleException.class);
        }

        @Test
        @DisplayName("no revierte reversos ni movimientos de otra cuenta")
        void validaElOriginal() {
            Cuenta cuenta = cuenta("478758", "2000", true);
            Cuenta otra = cuenta("585545", "1000", true);
            Movimiento retiro = cuenta.registrarMovimiento(Dinero.de("-100"), null, AHORA);
            Movimiento reverso = cuenta.revertir(retiro, AHORA);

            assertThatThrownBy(() -> cuenta.revertir(reverso, AHORA)).isInstanceOf(DatoInvalidoException.class);
            assertThatThrownBy(() -> otra.revertir(retiro, AHORA)).isInstanceOf(MovimientoNoEncontradoException.class);
        }
    }

    @Nested
    @DisplayName("al actualizarse")
    class Actualizacion {

        @Test
        @DisplayName("cambia solo los datos enviados y nunca el saldo inicial")
        void actualizaParcialmente() {
            Cuenta cuenta = cuenta("478758", "2000", true);

            cuenta.actualizar(TipoCuenta.CORRIENTE, null, AHORA);
            assertThat(cuenta.getTipo()).isEqualTo(TipoCuenta.CORRIENTE);
            assertThat(cuenta.isEstado()).isTrue();

            cuenta.actualizar(null, false, AHORA);
            assertThat(cuenta.getTipo()).isEqualTo(TipoCuenta.CORRIENTE);
            assertThat(cuenta.isEstado()).isFalse();
            assertThat(cuenta.getSaldoInicial()).isEqualTo(Dinero.de("2000"));
        }

        @Test
        @DisplayName("inactivar es idempotente")
        void inactivarEsIdempotente() {
            Cuenta cuenta = cuenta("478758", "2000", true);

            assertThat(cuenta.inactivar(AHORA)).isTrue();
            assertThat(cuenta.inactivar(AHORA)).isFalse();
            assertThat(cuenta.isEstado()).isFalse();
        }

        @Test
        @DisplayName("verifica la version esperada (If-Match)")
        void verificaVersion() {
            Cuenta cuenta = Cuenta.reconstituir(
                    new NumeroCuenta("478758"),
                    TipoCuenta.AHORROS,
                    new Cuenta.Saldos(Dinero.de("2000"), Dinero.de("1425")),
                    true,
                    TITULAR,
                    new Auditoria(APERTURA, AHORA, 3));

            cuenta.verificarVersion(null);
            cuenta.verificarVersion(3L);
            assertThatThrownBy(() -> cuenta.verificarVersion(2L)).isInstanceOf(VersionDesactualizadaException.class);
            assertThat(cuenta.getSaldoDisponible()).isEqualTo(Dinero.de("1425"));
            assertThat(cuenta.getClienteId()).isEqualTo(TITULAR);
            assertThat(cuenta.perteneceA(new ClienteId(UUID.randomUUID()))).isFalse();
        }
    }
}
