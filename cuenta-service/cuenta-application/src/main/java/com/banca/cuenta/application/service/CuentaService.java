package com.banca.cuenta.application.service;

import com.banca.cuenta.application.command.AbrirCuentaCommand;
import com.banca.cuenta.application.command.ActualizarCuentaCommand;
import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.in.AbrirCuentaUseCase;
import com.banca.cuenta.application.port.in.ActualizarCuentaUseCase;
import com.banca.cuenta.application.port.in.ConsultarCuentaUseCase;
import com.banca.cuenta.application.port.out.ClienteSnapshotRepositoryPort;
import com.banca.cuenta.application.port.out.CuentaRepositoryPort;
import com.banca.cuenta.application.port.out.UnidadDeTrabajoPort;
import com.banca.cuenta.application.port.out.UsuarioActualPort;
import com.banca.cuenta.domain.exception.ClienteNoDisponibleException;
import com.banca.cuenta.domain.exception.CuentaDuplicadaException;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/** Casos de uso de cuentas (F1: crear, leer y actualizar). */
public class CuentaService implements AbrirCuentaUseCase, ConsultarCuentaUseCase, ActualizarCuentaUseCase {

    private final CuentaRepositoryPort cuentas;
    private final ClienteSnapshotRepositoryPort clientes;
    private final UnidadDeTrabajoPort unidadDeTrabajo;
    private final Autorizacion autorizacion;
    private final Clock clock;

    /**
     * Crea el servicio.
     *
     * @param cuentas repositorio de cuentas
     * @param clientes replica local de clientes
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj del sistema
     */
    public CuentaService(
            CuentaRepositoryPort cuentas,
            ClienteSnapshotRepositoryPort clientes,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        this.cuentas = cuentas;
        this.clientes = clientes;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.autorizacion = new Autorizacion(usuarioActual);
        this.clock = clock;
    }

    @Override
    public CuentaResultado abrir(AbrirCuentaCommand comando) {
        return unidadDeTrabajo.enTransaccion(() -> {
            if (cuentas.existe(comando.numero())) {
                throw new CuentaDuplicadaException();
            }
            clientes.buscar(comando.clienteId())
                    .filter(ClienteSnapshot::puedeAbrirCuentas)
                    .orElseThrow(ClienteNoDisponibleException::new);
            Cuenta cuenta = Cuenta.abrir(
                    comando.numero(),
                    comando.tipo(),
                    comando.saldoInicial(),
                    comando.estado(),
                    comando.clienteId(),
                    clock.instant());
            return CuentaResultado.de(cuentas.guardar(cuenta));
        });
    }

    @Override
    public CuentaResultado obtener(NumeroCuenta numero) {
        return unidadDeTrabajo.soloLectura(() -> CuentaResultado.de(cuentas.buscar(numero)
                .filter(cuenta -> autorizacion.puedeVer(cuenta.getClienteId()))
                .orElseThrow(CuentaNoEncontradaException::new)));
    }

    @Override
    public Pagina<CuentaResultado> listar(ClienteId titular, SolicitudPagina solicitud) {
        ClienteId filtro;
        if (autorizacion.esAdmin()) {
            filtro = titular;
        } else {
            Optional<ClienteId> propio = autorizacion.clienteActual();
            if (propio.isEmpty()) {
                return new Pagina<>(List.of(), solicitud.numero(), solicitud.tamano(), 0);
            }
            filtro = propio.get();
        }
        return unidadDeTrabajo.soloLectura(
                () -> cuentas.listar(filtro, solicitud).map(CuentaResultado::de));
    }

    @Override
    public CuentaResultado actualizar(NumeroCuenta numero, ActualizarCuentaCommand comando, Long versionEsperada) {
        return unidadDeTrabajo.enTransaccion(() -> {
            Cuenta cuenta = cuentas.buscar(numero).orElseThrow(CuentaNoEncontradaException::new);
            cuenta.verificarVersion(versionEsperada);
            cuenta.actualizar(comando.tipo(), comando.estado(), clock.instant());
            return CuentaResultado.de(cuentas.guardar(cuenta));
        });
    }
}
