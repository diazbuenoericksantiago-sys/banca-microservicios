package com.banca.cuenta.application.service;

import com.banca.cuenta.application.command.RegistrarMovimientoCommand;
import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.MovimientoRegistrado;
import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.RegistroIdempotencia;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.in.ActualizarMovimientoUseCase;
import com.banca.cuenta.application.port.in.ConsultarMovimientoUseCase;
import com.banca.cuenta.application.port.in.RegistrarMovimientoUseCase;
import com.banca.cuenta.application.port.in.RevertirMovimientoUseCase;
import com.banca.cuenta.application.port.out.CuentaRepositoryPort;
import com.banca.cuenta.application.port.out.IdempotenciaPort;
import com.banca.cuenta.application.port.out.MovimientoRepositoryPort;
import com.banca.cuenta.application.port.out.MovimientoRepositoryPort.MovimientoConTitular;
import com.banca.cuenta.application.port.out.UnidadDeTrabajoPort;
import com.banca.cuenta.application.port.out.UsuarioActualPort;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.exception.IdempotenciaConflictoException;
import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import com.banca.cuenta.domain.exception.MovimientoYaRevertidoException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Movimiento;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Casos de uso de movimientos (F2/F3).
 *
 * <p>Cada movimiento se registra en una transaccion que bloquea la fila de la cuenta, aplica la regla de saldo del
 * dominio y guarda cuenta, movimiento y registro de idempotencia juntos: o se persiste todo o nada.
 */
public class MovimientoService
        implements RegistrarMovimientoUseCase,
                ConsultarMovimientoUseCase,
                ActualizarMovimientoUseCase,
                RevertirMovimientoUseCase {

    private final CuentaRepositoryPort cuentas;
    private final MovimientoRepositoryPort movimientos;
    private final IdempotenciaPort idempotencia;
    private final UnidadDeTrabajoPort unidadDeTrabajo;
    private final Autorizacion autorizacion;
    private final Clock clock;

    /**
     * Crea el servicio.
     *
     * @param dependencias puertos de salida
     * @param clock reloj del sistema
     */
    public MovimientoService(Dependencias dependencias, Clock clock) {
        this.cuentas = dependencias.cuentas();
        this.movimientos = dependencias.movimientos();
        this.idempotencia = dependencias.idempotencia();
        this.unidadDeTrabajo = dependencias.unidadDeTrabajo();
        this.autorizacion = new Autorizacion(dependencias.usuarioActual());
        this.clock = clock;
    }

    @Override
    public MovimientoRegistrado registrar(RegistrarMovimientoCommand comando, UUID claveIdempotencia) {
        Objects.requireNonNull(claveIdempotencia, "claveIdempotencia");
        String sujeto = autorizacion.sujeto();
        String huella = comando.huella();
        return unidadDeTrabajo.enTransaccion(() -> {
            Cuenta cuenta = cuentaVisibleBloqueada(comando.numero());
            Optional<RegistroIdempotencia> previo = idempotencia.buscar(sujeto, claveIdempotencia);
            if (previo.isPresent()) {
                return repetir(previo.get(), huella);
            }
            Instant ahora = clock.instant();
            Movimiento movimiento = cuenta.registrarMovimiento(comando.valor(), comando.descripcion(), ahora);
            cuentas.guardar(cuenta);
            Movimiento guardado = movimientos.guardar(movimiento);
            idempotencia.guardar(
                    new RegistroIdempotencia(sujeto, claveIdempotencia, huella, guardado.getMovimientoId(), ahora));
            return new MovimientoRegistrado(MovimientoResultado.de(guardado), false);
        });
    }

    private Cuenta cuentaVisibleBloqueada(NumeroCuenta numero) {
        return cuentas.bloquear(numero)
                .filter(cuenta -> autorizacion.puedeVer(cuenta.getClienteId()))
                .orElseThrow(CuentaNoEncontradaException::new);
    }

    private MovimientoRegistrado repetir(RegistroIdempotencia registro, String huella) {
        if (!registro.huella().equals(huella)) {
            throw new IdempotenciaConflictoException();
        }
        Movimiento original = movimientos
                .buscar(registro.movimientoId())
                .map(MovimientoConTitular::movimiento)
                .orElseThrow(MovimientoNoEncontradoException::new);
        return new MovimientoRegistrado(MovimientoResultado.de(original), true);
    }

    @Override
    public MovimientoResultado obtener(MovimientoId movimientoId) {
        return unidadDeTrabajo.soloLectura(() -> movimientos
                .buscar(movimientoId)
                .filter(encontrado -> autorizacion.puedeVer(encontrado.titular()))
                .map(encontrado -> MovimientoResultado.de(encontrado.movimiento()))
                .orElseThrow(MovimientoNoEncontradoException::new));
    }

    @Override
    public Pagina<MovimientoResultado> listar(FiltroMovimientos filtro, SolicitudPagina solicitud) {
        FiltroMovimientos efectivo = filtro;
        if (!autorizacion.esAdmin()) {
            Optional<ClienteId> propio = autorizacion.clienteActual();
            if (propio.isEmpty()) {
                return new Pagina<>(List.of(), solicitud.numero(), solicitud.tamano(), 0);
            }
            efectivo = filtro.delCliente(propio.get());
        }
        FiltroMovimientos criterios = efectivo;
        return unidadDeTrabajo.soloLectura(() -> {
            if (criterios.numeroCuenta() != null) {
                cuentas.buscar(criterios.numeroCuenta())
                        .filter(cuenta -> autorizacion.puedeVer(cuenta.getClienteId()))
                        .orElseThrow(CuentaNoEncontradaException::new);
            }
            return movimientos.listar(criterios, solicitud).map(MovimientoResultado::de);
        });
    }

    @Override
    public MovimientoResultado actualizarDescripcion(MovimientoId movimientoId, String descripcion) {
        return unidadDeTrabajo.enTransaccion(() -> {
            Movimiento movimiento = movimientos
                    .buscar(movimientoId)
                    .map(MovimientoConTitular::movimiento)
                    .orElseThrow(MovimientoNoEncontradoException::new);
            movimiento.cambiarDescripcion(descripcion);
            return MovimientoResultado.de(movimientos.guardar(movimiento));
        });
    }

    @Override
    public MovimientoResultado revertir(MovimientoId movimientoId) {
        return unidadDeTrabajo.enTransaccion(() -> {
            Movimiento original = movimientos
                    .buscar(movimientoId)
                    .map(MovimientoConTitular::movimiento)
                    .orElseThrow(MovimientoNoEncontradoException::new);
            Cuenta cuenta = cuentas.bloquear(original.getNumeroCuenta()).orElseThrow(CuentaNoEncontradaException::new);
            if (movimientos.tieneReverso(movimientoId)) {
                throw new MovimientoYaRevertidoException();
            }
            Movimiento reverso = cuenta.revertir(original, clock.instant());
            cuentas.guardar(cuenta);
            return MovimientoResultado.de(movimientos.guardar(reverso));
        });
    }

    /**
     * Puertos de salida del servicio.
     *
     * @param cuentas repositorio de cuentas
     * @param movimientos repositorio de movimientos
     * @param idempotencia registro de solicitudes procesadas
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     */
    public record Dependencias(
            CuentaRepositoryPort cuentas,
            MovimientoRepositoryPort movimientos,
            IdempotenciaPort idempotencia,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo) {}
}
