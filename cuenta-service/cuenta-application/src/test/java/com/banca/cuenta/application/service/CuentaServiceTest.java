package com.banca.cuenta.application.service;

import static com.banca.cuenta.application.service.Soporte.JOSE;
import static com.banca.cuenta.application.service.Soporte.MARIANELA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.application.command.AbrirCuentaCommand;
import com.banca.cuenta.application.command.ActualizarCuentaCommand;
import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.exception.ClienteNoDisponibleException;
import com.banca.cuenta.domain.exception.CuentaDuplicadaException;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.exception.VersionDesactualizadaException;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CuentaServiceTest {

    private static final SolicitudPagina PAGINA = new SolicitudPagina(0, 20, "numeroCuenta", true);
    private static final NumeroCuenta CUENTA_JOSE = new NumeroCuenta("478758");

    private final Soporte.CuentasEnMemoria cuentas = new Soporte.CuentasEnMemoria();
    private final Soporte.SnapshotsEnMemoria clientes = new Soporte.SnapshotsEnMemoria();
    private final Soporte.UsuarioFalso usuario = new Soporte.UsuarioFalso();
    private final Soporte.UnidadDeTrabajoDirecta unidad = new Soporte.UnidadDeTrabajoDirecta();
    private final CuentaService servicio = new CuentaService(cuentas, clientes, usuario, unidad, Soporte.RELOJ);

    @BeforeEach
    void clientesSincronizados() {
        clientes.guardar(new ClienteSnapshot(JOSE, "Jose Lema", true, false, 0));
        clientes.guardar(new ClienteSnapshot(MARIANELA, "Marianela Montalvo", true, false, 0));
    }

    private CuentaResultado abrir(String numero, String saldo, com.banca.cuenta.domain.model.ClienteId titular) {
        return servicio.abrir(
                new AbrirCuentaCommand(new NumeroCuenta(numero), TipoCuenta.AHORROS, Dinero.de(saldo), true, titular));
    }

    @Test
    void abreUnaCuentaParaUnClienteActivo() {
        CuentaResultado cuenta = abrir("478758", "2000", JOSE);

        assertThat(cuenta.saldoDisponible()).isEqualTo(Dinero.de("2000"));
        assertThat(cuenta.clienteId()).isEqualTo(JOSE);
        assertThat(cuenta.version()).isZero();
        assertThat(unidad.escrituras).isEqualTo(1);
    }

    @Test
    void rechazaNumerosDuplicadosYClientesNoDisponibles() {
        abrir("478758", "2000", JOSE);
        clientes.guardar(new ClienteSnapshot(MARIANELA, "Marianela Montalvo", false, false, 1));

        assertThatThrownBy(() -> abrir("478758", "10", JOSE)).isInstanceOf(CuentaDuplicadaException.class);
        assertThatThrownBy(() -> abrir("225487", "100", MARIANELA)).isInstanceOf(ClienteNoDisponibleException.class);
        assertThatThrownBy(() ->
                        abrir("495878", "0", new com.banca.cuenta.domain.model.ClienteId(java.util.UUID.randomUUID())))
                .isInstanceOf(ClienteNoDisponibleException.class);
    }

    @Test
    void unClienteSoloConsultaSusCuentas() {
        abrir("478758", "2000", JOSE);
        abrir("225487", "100", MARIANELA);
        usuario.comoCliente(JOSE);

        assertThat(servicio.obtener(CUENTA_JOSE).numero()).isEqualTo(CUENTA_JOSE);
        assertThatThrownBy(() -> servicio.obtener(new NumeroCuenta("225487")))
                .isInstanceOf(CuentaNoEncontradaException.class);
        assertThat(servicio.listar(MARIANELA, PAGINA).contenido())
                .extracting(CuentaResultado::numero)
                .containsExactly(CUENTA_JOSE);
        assertThat(unidad.lecturas).isEqualTo(3);
    }

    @Test
    void unAdministradorConsultaTodasOFiltraPorTitular() {
        abrir("478758", "2000", JOSE);
        abrir("225487", "100", MARIANELA);

        assertThat(servicio.listar(null, PAGINA).totalElementos()).isEqualTo(2);
        assertThat(servicio.listar(MARIANELA, PAGINA).contenido())
                .extracting(c -> c.numero().valor())
                .containsExactly("225487");
        assertThat(servicio.obtener(new NumeroCuenta("225487")).clienteId()).isEqualTo(MARIANELA);
    }

    @Test
    void sinIdentidadDeClienteNoSeListaNada() {
        abrir("478758", "2000", JOSE);
        usuario.sujeto = "no-es-un-uuid";
        usuario.admin = false;

        assertThat(servicio.listar(null, PAGINA).contenido()).isEmpty();
    }

    @Test
    void actualizaTipoYEstadoConControlDeVersion() {
        abrir("478758", "2000", JOSE);

        CuentaResultado actualizada =
                servicio.actualizar(CUENTA_JOSE, new ActualizarCuentaCommand(TipoCuenta.CORRIENTE, false), 0L);

        assertThat(actualizada.tipo()).isEqualTo(TipoCuenta.CORRIENTE);
        assertThat(actualizada.estado()).isFalse();
        assertThat(actualizada.version()).isEqualTo(1);
        assertThatThrownBy(() -> servicio.actualizar(CUENTA_JOSE, new ActualizarCuentaCommand(null, true), 0L))
                .isInstanceOf(VersionDesactualizadaException.class);
        assertThatThrownBy(() ->
                        servicio.actualizar(new NumeroCuenta("999999"), new ActualizarCuentaCommand(null, true), null))
                .isInstanceOf(CuentaNoEncontradaException.class);
    }
}
