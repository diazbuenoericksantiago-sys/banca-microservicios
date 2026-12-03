package com.banca.cuenta.infrastructure.adapter.in.rest;

import com.banca.cuenta.application.command.AbrirCuentaCommand;
import com.banca.cuenta.application.command.ActualizarCuentaCommand;
import com.banca.cuenta.application.command.RegistrarMovimientoCommand;
import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.application.model.EstadoCuenta;
import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaActualizarRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaCrearRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaModificarRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.EstadoCuentaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.MovimientoRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.MovimientoResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.PaginaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.ReporteFilaResponse;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Traduccion entre los DTO de la API y los comandos/resultados de la capa de aplicacion.
 *
 * <p>Los value objects del dominio validan nuevamente cada dato: la validacion de los DTO es la primera
 * barrera, no la unica.
 */
public final class CuentaRestMapper {

    private final ZoneId zona;

    /**
     * Crea el traductor.
     *
     * @param zona zona horaria en la que se interpretan los dias del reporte
     */
    public CuentaRestMapper(ZoneId zona) {
        this.zona = Objects.requireNonNull(zona, "zona");
    }

    /**
     * Numero de cuenta recibido en la ruta. Un valor mal formado no puede existir: se responde 404 sin
     * revelar la regla de formato.
     *
     * @param valor texto de la ruta
     * @return numero de cuenta
     * @throws CuentaNoEncontradaException si el formato es invalido
     */
    public static NumeroCuenta numeroDeRuta(String valor) {
        if (!NumeroCuenta.esValido(valor)) {
            throw new CuentaNoEncontradaException();
        }
        return new NumeroCuenta(valor);
    }

    /**
     * Alta de cuenta.
     *
     * @param request peticion validada
     * @return comando
     */
    public AbrirCuentaCommand aComando(CuentaCrearRequest request) {
        return new AbrirCuentaCommand(
                new NumeroCuenta(request.numeroCuenta()),
                TipoCuenta.desde(request.tipo()),
                Dinero.de("saldoInicial", request.saldoInicial()),
                !Boolean.FALSE.equals(request.estado()),
                ClienteId.de(request.clienteId()));
    }

    /**
     * Reemplazo completo de una cuenta.
     *
     * @param request peticion validada
     * @return comando
     */
    public ActualizarCuentaCommand aComando(CuentaActualizarRequest request) {
        return new ActualizarCuentaCommand(TipoCuenta.desde(request.tipo()), request.estado());
    }

    /**
     * Modificacion parcial de una cuenta.
     *
     * @param request peticion validada
     * @return comando con {@code null} en los campos que no cambian
     */
    public ActualizarCuentaCommand aComando(CuentaModificarRequest request) {
        TipoCuenta tipo = request.tipo() == null ? null : TipoCuenta.desde(request.tipo());
        return new ActualizarCuentaCommand(tipo, request.estado());
    }

    /**
     * Registro de movimiento.
     *
     * @param request peticion validada
     * @return comando
     */
    public RegistrarMovimientoCommand aComando(MovimientoRequest request) {
        return new RegistrarMovimientoCommand(
                new NumeroCuenta(request.numeroCuenta()), Dinero.de("valor", request.valor()), request.descripcion());
    }

    /**
     * Cuenta.
     *
     * @param resultado cuenta
     * @return respuesta
     */
    public CuentaResponse aRespuesta(CuentaResultado resultado) {
        return new CuentaResponse(
                resultado.numero().valor(),
                resultado.tipo().etiqueta(),
                resultado.saldoInicial().valor(),
                resultado.saldoDisponible().valor(),
                resultado.estado(),
                resultado.clienteId().toString());
    }

    /**
     * Movimiento.
     *
     * @param resultado movimiento
     * @return respuesta
     */
    public MovimientoResponse aRespuesta(MovimientoResultado resultado) {
        return new MovimientoResponse(
                resultado.movimientoId().toString(),
                resultado.numeroCuenta().valor(),
                resultado.fecha(),
                resultado.tipo().name(),
                resultado.valor().valor(),
                resultado.saldo().valor(),
                resultado.descripcion(),
                texto(resultado.reversoDe()));
    }

    /**
     * Pagina de resultados.
     *
     * @param pagina pagina de la capa de aplicacion
     * @param mapeo conversion de cada elemento
     * @param <T> tipo de origen
     * @param <R> tipo de respuesta
     * @return pagina de la API
     */
    public <T, R> PaginaResponse<R> aPagina(Pagina<T> pagina, Function<T, R> mapeo) {
        return new PaginaResponse<>(
                pagina.contenido().stream().map(mapeo).toList(),
                pagina.numero(),
                pagina.tamano(),
                pagina.totalElementos(),
                pagina.totalPaginas());
    }

    /**
     * Estado de cuenta en formato anidado.
     *
     * @param estado reporte
     * @return respuesta anidada
     */
    public EstadoCuentaResponse aReporteAnidado(EstadoCuenta estado) {
        List<EstadoCuentaResponse.Cuenta> cuentas = estado.cuentas().stream()
                .map(cuenta -> new EstadoCuentaResponse.Cuenta(
                        cuenta.numeroCuenta().valor(),
                        cuenta.tipo().etiqueta(),
                        cuenta.saldoInicial().valor(),
                        cuenta.saldoDisponible().valor(),
                        cuenta.estado(),
                        cuenta.totalCreditos().valor(),
                        cuenta.totalDebitos().valor(),
                        cuenta.movimientos().stream()
                                .map(m -> new EstadoCuentaResponse.Movimiento(
                                        m.movimientoId().toString(),
                                        m.fecha(),
                                        m.tipo().name(),
                                        m.valor().valor(),
                                        m.saldo().valor(),
                                        m.descripcion()))
                                .toList()))
                .toList();
        return new EstadoCuentaResponse(
                estado.clienteId().toString(), estado.cliente(), estado.fechaInicio(), estado.fechaFin(), cuentas);
    }

    /**
     * Estado de cuenta en formato plano: una fila por movimiento con las columnas del enunciado, del mas
     * reciente al mas antiguo.
     *
     * @param estado reporte
     * @return filas
     */
    public List<ReporteFilaResponse> aReportePlano(EstadoCuenta estado) {
        return estado.cuentas().stream()
                .flatMap(cuenta -> cuenta.movimientos().stream()
                        .map(m -> new FilaOrdenable(
                                m.fecha().toEpochMilli(),
                                m.movimientoId().toString(),
                                new ReporteFilaResponse(
                                        m.fecha().atZone(zona).toLocalDate(),
                                        estado.cliente(),
                                        cuenta.numeroCuenta().valor(),
                                        cuenta.tipo().etiqueta(),
                                        cuenta.saldoInicial().valor(),
                                        cuenta.estado(),
                                        m.valor().valor(),
                                        m.saldo().valor()))))
                .sorted(Comparator.comparingLong(FilaOrdenable::instante)
                        .reversed()
                        .thenComparing(FilaOrdenable::desempate))
                .map(FilaOrdenable::fila)
                .toList();
    }

    private static String texto(MovimientoId id) {
        return id == null ? null : id.toString();
    }

    private record FilaOrdenable(long instante, String desempate, ReporteFilaResponse fila) {}
}
