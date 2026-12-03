package com.banca.cuenta.application.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.application.command.RegistrarMovimientoCommand;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ModelosTest {

    @Test
    void paginaCalculaTotalesYTransforma() {
        Pagina<Integer> pagina = new Pagina<>(List.of(1, 2), 0, 2, 5);

        assertThat(pagina.totalPaginas()).isEqualTo(3);
        assertThat(pagina.map(n -> n * 10).contenido()).containsExactly(10, 20);
        assertThat(new Pagina<>(List.of(), 0, 0, 0).totalPaginas()).isZero();
    }

    @Test
    void solicitudDePaginaValidaLimites() {
        assertThatThrownBy(() -> new SolicitudPagina(-1, 10, "fecha", true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SolicitudPagina(0, 0, "fecha", true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void filtroRestringidoAlTitular() {
        ClienteId titular = new ClienteId(UUID.randomUUID());
        FiltroMovimientos filtro = new FiltroMovimientos(new NumeroCuenta("478758"), null, null, null);

        assertThat(filtro.delCliente(titular).clienteId()).isEqualTo(titular);
        assertThat(filtro.delCliente(titular).numeroCuenta()).isEqualTo(filtro.numeroCuenta());
    }

    @Test
    void laHuellaIdentificaElContenidoDeLaSolicitud() {
        RegistrarMovimientoCommand retiro =
                new RegistrarMovimientoCommand(new NumeroCuenta("478758"), Dinero.de("-575"), null);

        assertThat(retiro.huella())
                .hasSize(64)
                .isEqualTo(
                        new RegistrarMovimientoCommand(new NumeroCuenta("478758"), Dinero.de("-575.00"), null).huella())
                .isNotEqualTo(
                        new RegistrarMovimientoCommand(new NumeroCuenta("478758"), Dinero.de("-575"), "x").huella());
    }

    @Test
    void elReporteEsInmutable() {
        List<EstadoCuenta.CuentaEstado> cuentas = new ArrayList<>();
        EstadoCuenta reporte = new EstadoCuenta(null, "Jose Lema", null, null, cuentas);

        cuentas.add(null);

        assertThat(reporte.cuentas()).isEmpty();
    }
}
