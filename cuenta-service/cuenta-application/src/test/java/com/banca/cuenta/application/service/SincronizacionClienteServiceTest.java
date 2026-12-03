package com.banca.cuenta.application.service;

import static com.banca.cuenta.application.service.Soporte.JOSE;
import static org.assertj.core.api.Assertions.assertThat;

import com.banca.cuenta.application.model.EventoCliente;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SincronizacionClienteServiceTest {

    private final Soporte.SnapshotsEnMemoria clientes = new Soporte.SnapshotsEnMemoria();
    private final Soporte.CuentasEnMemoria cuentas = new Soporte.CuentasEnMemoria();
    private final Soporte.ProcesadosEnMemoria procesados = new Soporte.ProcesadosEnMemoria();
    private final SincronizacionClienteService servicio = new SincronizacionClienteService(
            clientes, cuentas, procesados, new Soporte.UnidadDeTrabajoDirecta(), Soporte.RELOJ);

    private static EventoCliente evento(String nombre, boolean estado, boolean eliminado, long version) {
        return new EventoCliente(UUID.randomUUID(), JOSE, nombre, estado, eliminado, version);
    }

    @Test
    void creaYActualizaLaReplica() {
        assertThat(servicio.aplicar(evento("Jose Lema", true, false, 0))).isTrue();
        assertThat(servicio.aplicar(evento("Jose A. Lema", false, false, 1))).isTrue();

        assertThat(clientes.datos.get(JOSE).nombre()).isEqualTo("Jose A. Lema");
        assertThat(clientes.datos.get(JOSE).puedeAbrirCuentas()).isFalse();
    }

    @Test
    @DisplayName("un evento repetido se ignora (consumidor idempotente)")
    void eventoDuplicado() {
        EventoCliente evento = evento("Jose Lema", true, false, 0);

        assertThat(servicio.aplicar(evento)).isTrue();
        assertThat(servicio.aplicar(evento)).isFalse();
        assertThat(procesados.datos).hasSize(1);
    }

    @Test
    @DisplayName("un evento atrasado no pisa una version mas nueva")
    void eventoFueraDeOrden() {
        servicio.aplicar(evento("Jose A. Lema", true, false, 2));

        assertThat(servicio.aplicar(evento("Jose Lema", true, false, 1))).isTrue();

        assertThat(clientes.datos.get(JOSE).nombre()).isEqualTo("Jose A. Lema");
        assertThat(clientes.datos.get(JOSE).version()).isEqualTo(2);
    }

    @Test
    @DisplayName("al eliminarse el cliente se inactivan sus cuentas")
    void clienteEliminado() {
        cuentas.guardar(Cuenta.abrir(
                new NumeroCuenta("478758"), TipoCuenta.AHORROS, Dinero.de("2000"), true, JOSE, Soporte.AHORA));
        servicio.aplicar(evento("Jose Lema", true, false, 0));

        servicio.aplicar(evento("Jose Lema", false, true, 1));

        assertThat(cuentas.datos.get(new NumeroCuenta("478758")).isEstado()).isFalse();
        assertThat(clientes.datos.get(JOSE).eliminado()).isTrue();
    }
}
