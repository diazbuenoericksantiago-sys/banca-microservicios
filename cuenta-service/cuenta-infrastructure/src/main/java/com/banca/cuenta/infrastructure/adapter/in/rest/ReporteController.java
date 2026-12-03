package com.banca.cuenta.infrastructure.adapter.in.rest;

import com.banca.cuenta.application.model.EstadoCuenta;
import com.banca.cuenta.application.port.in.GenerarReporteUseCase;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.EstadoCuentaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.Patrones;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.ReporteFilaResponse;
import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.SolicitudInvalidaException;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reporte "Estado de cuenta" (F4): cuentas del cliente con sus saldos y los movimientos del periodo.
 *
 * <p>El periodo se indica con {@code fecha=inicio,fin} (o un solo dia) o con {@code fechaInicio} y
 * {@code fechaFin}; los dias se interpretan en la zona horaria del banco. Un bulkhead limita los reportes
 * concurrentes para que no consuman las conexiones que necesitan los movimientos.
 */
@RestController
@RequestMapping("/api/reportes")
@Tag(name = "Reportes", description = "Estado de cuenta")
public class ReporteController {

    private static final String RANGO = "^\\d{4}-\\d{2}-\\d{2}(,\\d{4}-\\d{2}-\\d{2})?$";
    private static final String BULKHEAD = "reportes";

    private final GenerarReporteUseCase generar;
    private final CuentaRestMapper mapper;

    /**
     * Crea el controlador.
     *
     * @param generar caso de uso del reporte
     * @param mapper traductor de DTO
     */
    public ReporteController(GenerarReporteUseCase generar, CuentaRestMapper mapper) {
        this.generar = generar;
        this.mapper = mapper;
    }

    /**
     * Estado de cuenta agrupado por cuenta, con totales de creditos y debitos.
     *
     * @param cliente identificador del cliente
     * @param fecha rango {@code AAAA-MM-DD,AAAA-MM-DD} o un dia {@code AAAA-MM-DD}
     * @param fechaInicio alternativa a {@code fecha}: primer dia
     * @param fechaFin alternativa a {@code fecha}: ultimo dia
     * @param formato {@code anidado} (por defecto) o {@code plano}
     * @return estado de cuenta
     */
    @GetMapping
    @Bulkhead(name = BULKHEAD)
    @Operation(
            summary = "Estado de cuenta",
            description = "ADMIN o el propio cliente (otro cliente recibe 404). Periodo maximo: 366 dias. "
                    + "Con formato=plano devuelve una fila por movimiento con las columnas del enunciado.")
    public EstadoCuentaResponse estadoDeCuenta(
            @Parameter(description = "clienteId del cliente", required = true)
                    @RequestParam
                    @Pattern(regexp = Patrones.UUID, message = Patrones.FORMATO_INVALIDO)
                    String cliente,
            @Parameter(example = "2022-02-01,2022-02-10")
                    @RequestParam(required = false)
                    @Pattern(regexp = RANGO, message = Patrones.FORMATO_INVALIDO)
                    String fecha,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @Parameter(description = "anidado | plano")
                    @RequestParam(defaultValue = "anidado")
                    @Pattern(regexp = "^anidado$", message = "debe ser anidado o plano")
                    String formato) {
        return mapper.aReporteAnidado(generar(cliente, fecha, fechaInicio, fechaFin));
    }

    /**
     * Estado de cuenta en formato plano: una fila por movimiento, del mas reciente al mas antiguo.
     *
     * @param cliente identificador del cliente
     * @param fecha rango {@code AAAA-MM-DD,AAAA-MM-DD} o un dia {@code AAAA-MM-DD}
     * @param fechaInicio alternativa a {@code fecha}: primer dia
     * @param fechaFin alternativa a {@code fecha}: ultimo dia
     * @return filas del reporte
     */
    @GetMapping(params = "formato=plano")
    @Bulkhead(name = BULKHEAD)
    @Operation(summary = "Estado de cuenta (formato plano)")
    public List<ReporteFilaResponse> estadoDeCuentaPlano(
            @RequestParam @Pattern(regexp = Patrones.UUID, message = Patrones.FORMATO_INVALIDO) String cliente,
            @RequestParam(required = false) @Pattern(regexp = RANGO, message = Patrones.FORMATO_INVALIDO) String fecha,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
        return mapper.aReportePlano(generar(cliente, fecha, fechaInicio, fechaFin));
    }

    private EstadoCuenta generar(String cliente, String fecha, LocalDate fechaInicio, LocalDate fechaFin) {
        Periodo periodo = Periodo.de(fecha, fechaInicio, fechaFin);
        return generar.generar(ClienteId.de(cliente), periodo.inicio(), periodo.fin());
    }

    /**
     * Periodo del reporte.
     *
     * @param inicio primer dia
     * @param fin ultimo dia
     */
    record Periodo(LocalDate inicio, LocalDate fin) {

        /**
         * Interpreta los parametros de fecha.
         *
         * @param fecha rango o dia, ya validado por formato
         * @param fechaInicio primer dia alternativo
         * @param fechaFin ultimo dia alternativo
         * @return periodo
         * @throws SolicitudInvalidaException si faltan fechas, se mezclan ambas formas o una fecha no existe
         */
        static Periodo de(String fecha, LocalDate fechaInicio, LocalDate fechaFin) {
            boolean separadas = fechaInicio != null || fechaFin != null;
            if (fecha != null && separadas) {
                throw invalido("Use fecha o fechaInicio/fechaFin, no ambos");
            }
            if (fecha != null) {
                String[] partes = fecha.split(",");
                LocalDate inicio = parsear(partes[0]);
                return new Periodo(inicio, partes.length > 1 ? parsear(partes[1]) : inicio);
            }
            if (fechaInicio == null || fechaFin == null) {
                throw invalido("Indique fecha=AAAA-MM-DD,AAAA-MM-DD o fechaInicio y fechaFin");
            }
            return new Periodo(fechaInicio, fechaFin);
        }

        private static LocalDate parsear(String texto) {
            try {
                return LocalDate.parse(texto);
            } catch (DateTimeParseException e) {
                throw invalido("La fecha no existe en el calendario");
            }
        }

        private static SolicitudInvalidaException invalido(String mensaje) {
            return new SolicitudInvalidaException(ErrorCodes.SOLICITUD_INVALIDA, mensaje);
        }
    }
}
