package com.banca.cuenta.application.service;

import com.banca.cuenta.application.model.EstadoCuenta;
import com.banca.cuenta.application.model.EstadoCuenta.CuentaEstado;
import com.banca.cuenta.application.model.EstadoCuenta.MovimientoEstado;
import com.banca.cuenta.application.model.FilaReporte;
import com.banca.cuenta.application.port.in.GenerarReporteUseCase;
import com.banca.cuenta.application.port.out.ClienteSnapshotRepositoryPort;
import com.banca.cuenta.application.port.out.ReporteQueryPort;
import com.banca.cuenta.application.port.out.UnidadDeTrabajoPort;
import com.banca.cuenta.application.port.out.UsuarioActualPort;
import com.banca.cuenta.domain.exception.ClienteNoEncontradoException;
import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reporte "Estado de cuenta" (F4). Lee de la replica (transaccion de solo lectura) con una unica consulta y arma la
 * estructura cliente, cuentas con saldos y movimientos del periodo.
 *
 * <p>Los dias se interpretan en la zona horaria del banco: el 10/2 abarca de 00:00 a 23:59:59 hora local.
 */
public class ReporteService implements GenerarReporteUseCase {

    /** Rango maximo, para acotar el costo de la consulta. */
    public static final int MAXIMO_DIAS = 366;

    private static final String CAMPO_FECHA = "fecha";

    private final ReporteQueryPort consultas;
    private final ClienteSnapshotRepositoryPort clientes;
    private final UnidadDeTrabajoPort unidadDeTrabajo;
    private final Autorizacion autorizacion;
    private final ZoneId zona;

    /**
     * Crea el servicio.
     *
     * @param consultas consulta del estado de cuenta
     * @param clientes replica local de clientes
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     * @param zona zona horaria para interpretar los dias
     */
    public ReporteService(
            ReporteQueryPort consultas,
            ClienteSnapshotRepositoryPort clientes,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo,
            ZoneId zona) {
        this.consultas = consultas;
        this.clientes = clientes;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.autorizacion = new Autorizacion(usuarioActual);
        this.zona = zona;
    }

    @Override
    public EstadoCuenta generar(ClienteId clienteId, LocalDate fechaInicio, LocalDate fechaFin) {
        validarRango(fechaInicio, fechaFin);
        if (!autorizacion.puedeVer(clienteId)) {
            throw new ClienteNoEncontradoException();
        }
        return unidadDeTrabajo.soloLectura(() -> {
            ClienteSnapshot cliente = clientes.buscar(clienteId).orElseThrow(ClienteNoEncontradoException::new);
            List<FilaReporte> filas = consultas.estadoDeCuenta(
                    clienteId,
                    fechaInicio.atStartOfDay(zona).toInstant(),
                    fechaFin.plusDays(1).atStartOfDay(zona).toInstant());
            return new EstadoCuenta(clienteId, cliente.nombre(), fechaInicio, fechaFin, agrupar(filas));
        });
    }

    private static void validarRango(LocalDate inicio, LocalDate fin) {
        if (inicio == null || fin == null) {
            throw new DatoInvalidoException(CAMPO_FECHA, "el rango de fechas es obligatorio");
        }
        if (inicio.isAfter(fin)) {
            throw new DatoInvalidoException(CAMPO_FECHA, "la fecha inicial no puede ser posterior a la final");
        }
        if (ChronoUnit.DAYS.between(inicio, fin) >= MAXIMO_DIAS) {
            throw new DatoInvalidoException(CAMPO_FECHA, "el rango maximo es de " + MAXIMO_DIAS + " dias");
        }
    }

    private static List<CuentaEstado> agrupar(List<FilaReporte> filas) {
        Map<NumeroCuenta, List<FilaReporte>> porCuenta = new LinkedHashMap<>();
        for (FilaReporte fila : filas) {
            porCuenta
                    .computeIfAbsent(fila.numeroCuenta(), numero -> new ArrayList<>())
                    .add(fila);
        }
        return porCuenta.values().stream().map(ReporteService::cuenta).toList();
    }

    private static CuentaEstado cuenta(List<FilaReporte> filas) {
        FilaReporte primera = filas.getFirst();
        List<MovimientoEstado> movimientos = filas.stream()
                .map(FilaReporte::movimiento)
                .filter(Objects::nonNull)
                .map(detalle -> new MovimientoEstado(
                        detalle.movimientoId(),
                        detalle.fecha(),
                        TipoMovimiento.de(detalle.valor()),
                        detalle.valor(),
                        detalle.saldo(),
                        detalle.descripcion()))
                .toList();
        Dinero creditos = Dinero.CERO;
        Dinero debitos = Dinero.CERO;
        for (MovimientoEstado movimiento : movimientos) {
            if (movimiento.valor().esPositivo()) {
                creditos = creditos.sumar(movimiento.valor());
            } else {
                debitos = debitos.sumar(movimiento.valor());
            }
        }
        return new CuentaEstado(
                primera.numeroCuenta(),
                primera.tipo(),
                primera.saldoInicial(),
                primera.saldoDisponible(),
                primera.estado(),
                creditos,
                debitos,
                movimientos);
    }
}
