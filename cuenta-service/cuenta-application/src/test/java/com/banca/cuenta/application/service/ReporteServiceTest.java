package com.banca.cuenta.application.service;

import static com.banca.cuenta.application.service.Soporte.JOSE;
import static com.banca.cuenta.application.service.Soporte.MARIANELA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.application.model.EstadoCuenta;
import com.banca.cuenta.application.model.EstadoCuenta.CuentaEstado;
import com.banca.cuenta.domain.exception.ClienteNoEncontradoException;
import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReporteServiceTest {

    private static final ZoneId GUAYAQUIL = ZoneId.of("America/Guayaquil");
    private static final LocalDate INICIO = LocalDate.of(2022, 2, 1);
    private static final LocalDate FIN = LocalDate.of(2022, 2, 10);

    private final Soporte.CuentasEnMemoria cuentas = new Soporte.CuentasEnMemoria();
    private final Soporte.MovimientosEnMemoria movimientos = new Soporte.MovimientosEnMemoria(cuentas);
    private final Soporte.SnapshotsEnMemoria clientes = new Soporte.SnapshotsEnMemoria();
    private final Soporte.ReporteEnMemoria consultas = new Soporte.ReporteEnMemoria(cuentas, movimientos);
    private final Soporte.UsuarioFalso usuario = new Soporte.UsuarioFalso();
    private final Soporte.UnidadDeTrabajoDirecta unidad = new Soporte.UnidadDeTrabajoDirecta();
    private final ReporteService servicio = new ReporteService(consultas, clientes, usuario, unidad, GUAYAQUIL);

    @BeforeEach
    void datosDelEnunciado() {
        clientes.guardar(new ClienteSnapshot(MARIANELA, "Marianela Montalvo", true, false, 0));
        clientes.guardar(new ClienteSnapshot(JOSE, "Jose Lema", true, false, 0));
        movimiento(abrir("225487", TipoCuenta.CORRIENTE, "100"), "600", "2022-02-10T20:00:00Z");
        Cuenta ahorros = abrir("496825", TipoCuenta.AHORROS, "540");
        movimiento(ahorros, "-540", "2022-02-08T16:00:00Z");
        movimiento(ahorros, "100", "2022-02-11T05:30:00Z");
        abrir("585545", TipoCuenta.CORRIENTE, "1000");
    }

    private Cuenta abrir(String numero, TipoCuenta tipo, String saldo) {
        ClienteId titular = numero.equals("585545") ? JOSE : MARIANELA;
        return cuentas.guardar(Cuenta.abrir(
                new NumeroCuenta(numero),
                tipo,
                Dinero.de(saldo),
                true,
                titular,
                Instant.parse("2022-01-01T00:00:00Z")));
    }

    private void movimiento(Cuenta cuenta, String valor, String fecha) {
        Cuenta actual = cuentas.datos.get(cuenta.getNumero());
        movimientos.guardar(actual.registrarMovimiento(Dinero.de(valor), null, Instant.parse(fecha)));
        cuentas.guardar(actual);
    }

    @Test
    @DisplayName("F4: devuelve el cliente, sus cuentas con saldos y los movimientos del periodo")
    void estadoDeCuentaDelEnunciado() {
        EstadoCuenta reporte = servicio.generar(MARIANELA, INICIO, FIN);

        assertThat(reporte.cliente()).isEqualTo("Marianela Montalvo");
        assertThat(reporte.fechaInicio()).isEqualTo(INICIO);
        assertThat(reporte.fechaFin()).isEqualTo(FIN);
        assertThat(reporte.cuentas()).extracting(c -> c.numeroCuenta().valor()).containsExactly("225487", "496825");

        CuentaEstado corriente = reporte.cuentas().get(0);
        assertThat(corriente.saldoInicial()).isEqualTo(Dinero.de("100"));
        assertThat(corriente.saldoDisponible()).isEqualTo(Dinero.de("700"));
        assertThat(corriente.totalCreditos()).isEqualTo(Dinero.de("600"));
        assertThat(corriente.totalDebitos()).isEqualTo(Dinero.CERO);
        assertThat(corriente.movimientos()).singleElement().satisfies(m -> {
            assertThat(m.tipo()).isEqualTo(TipoMovimiento.DEPOSITO);
            assertThat(m.saldo()).isEqualTo(Dinero.de("700"));
        });

        CuentaEstado ahorros = reporte.cuentas().get(1);
        assertThat(ahorros.movimientos())
                .as("el deposito del 11/2 a las 00:30 hora local queda fuera del periodo")
                .singleElement()
                .satisfies(m -> assertThat(m.valor()).isEqualTo(Dinero.de("-540")));
        assertThat(ahorros.totalDebitos()).isEqualTo(Dinero.de("-540"));
        assertThat(unidad.lecturas).isEqualTo(1);
    }

    @Test
    @DisplayName("interpreta los dias en la zona horaria del banco")
    void limitesDelPeriodo() {
        servicio.generar(MARIANELA, INICIO, FIN);

        assertThat(consultas.desde).isEqualTo(Instant.parse("2022-02-01T05:00:00Z"));
        assertThat(consultas.hasta).isEqualTo(Instant.parse("2022-02-11T05:00:00Z"));
    }

    @Test
    void incluyeCuentasSinMovimientosEnElPeriodo() {
        EstadoCuenta reporte = servicio.generar(JOSE, INICIO, FIN);

        assertThat(reporte.cuentas()).singleElement().satisfies(c -> {
            assertThat(c.numeroCuenta().valor()).isEqualTo("585545");
            assertThat(c.movimientos()).isEmpty();
            assertThat(c.saldoDisponible()).isEqualTo(Dinero.de("1000"));
        });
    }

    @Test
    void validaElRangoDeFechas() {
        assertThatThrownBy(() -> servicio.generar(MARIANELA, null, FIN)).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> servicio.generar(MARIANELA, FIN, INICIO)).hasMessageContaining("posterior");
        assertThatThrownBy(() -> servicio.generar(MARIANELA, INICIO, INICIO.plusDays(366)))
                .hasMessageContaining("366");
        assertThat(servicio.generar(MARIANELA, INICIO, INICIO.plusDays(365)).cuentas())
                .hasSize(2);
    }

    @Test
    @DisplayName("un cliente no puede ver el reporte de otro (IDOR -> 404)")
    void propiedadDelReporte() {
        usuario.comoCliente(JOSE);

        assertThat(servicio.generar(JOSE, INICIO, FIN).cliente()).isEqualTo("Jose Lema");
        assertThatThrownBy(() -> servicio.generar(MARIANELA, INICIO, FIN))
                .isInstanceOf(ClienteNoEncontradoException.class);
    }

    @Test
    void clienteSinSincronizar() {
        assertThatThrownBy(() -> servicio.generar(new ClienteId(UUID.randomUUID()), INICIO, FIN))
                .isInstanceOf(ClienteNoEncontradoException.class);
    }
}
