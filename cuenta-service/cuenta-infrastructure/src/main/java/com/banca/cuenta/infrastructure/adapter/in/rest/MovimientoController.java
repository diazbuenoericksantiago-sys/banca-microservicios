package com.banca.cuenta.infrastructure.adapter.in.rest;

import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.MovimientoRegistrado;
import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.in.ActualizarMovimientoUseCase;
import com.banca.cuenta.application.port.in.ConsultarMovimientoUseCase;
import com.banca.cuenta.application.port.in.RegistrarMovimientoUseCase;
import com.banca.cuenta.application.port.in.RevertirMovimientoUseCase;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.MovimientoActualizarRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.MovimientoRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.MovimientoResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.PaginaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.Patrones;
import com.banca.platform.config.ChassisProperties;
import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.SolicitudInvalidaException;
import com.banca.platform.web.PaginacionSegura;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de movimientos (F1, F2 y F3).
 *
 * <p>El registro exige el encabezado {@code Idempotency-Key}: un reintento con la misma clave y el mismo
 * contenido devuelve el movimiento original sin aplicarlo dos veces. Los datos financieros de un movimiento no
 * se editan; un error se corrige con un reverso.
 */
@RestController
@RequestMapping("/api/movimientos")
@Tag(name = "Movimientos", description = "Depositos, retiros y reversos")
public class MovimientoController {

    /** Encabezado de idempotencia. */
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** Encabezado que indica que la respuesta corresponde a una solicitud ya procesada. */
    public static final String IDEMPOTENT_REPLAYED = "Idempotent-Replayed";

    private static final Set<String> ORDEN_PERMITIDO = Set.of("fecha", "valor");
    private static final String ADMIN = "hasRole('ADMIN')";
    private static final String MERGE_PATCH = "application/merge-patch+json";
    private static final String RUTA = "/api/movimientos/";

    private final RegistrarMovimientoUseCase registrar;
    private final ConsultarMovimientoUseCase consultar;
    private final ActualizarMovimientoUseCase actualizar;
    private final RevertirMovimientoUseCase revertir;
    private final CuentaRestMapper mapper;
    private final ZoneId zona;
    private final int maxPageSize;

    /**
     * Crea el controlador.
     *
     * @param registrar registro
     * @param consultar consultas
     * @param actualizar actualizacion de metadatos
     * @param revertir reverso
     * @param mapper traductor de DTO
     * @param zona zona horaria en la que se interpretan los filtros por dia
     * @param properties propiedades del chassis (limite de pagina)
     */
    public MovimientoController(
            RegistrarMovimientoUseCase registrar,
            ConsultarMovimientoUseCase consultar,
            ActualizarMovimientoUseCase actualizar,
            RevertirMovimientoUseCase revertir,
            CuentaRestMapper mapper,
            ZoneId zona,
            ChassisProperties properties) {
        this.registrar = registrar;
        this.consultar = consultar;
        this.actualizar = actualizar;
        this.revertir = revertir;
        this.mapper = mapper;
        this.zona = zona;
        this.maxPageSize = properties.web().maxPageSize();
    }

    /**
     * Registra un deposito (valor positivo) o un retiro (valor negativo).
     *
     * @param claveIdempotencia UUID generado por el cliente para este intento
     * @param request cuenta, valor y descripcion
     * @return 201 con el movimiento; en un reintento, el mismo movimiento con {@code Idempotent-Replayed: true}
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Registrar un movimiento",
            description = "ADMIN o el titular. Positivo = deposito, negativo = retiro. Sin saldo suficiente se "
                    + "responde 422 con el mensaje 'Saldo no disponible'.")
    public ResponseEntity<MovimientoResponse> registrar(
            @Parameter(description = "UUID unico por operacion; reintentar con la misma clave es seguro")
                    @RequestHeader(IDEMPOTENCY_KEY)
                    @Pattern(regexp = Patrones.UUID, message = Patrones.FORMATO_INVALIDO)
                    String claveIdempotencia,
            @Valid @RequestBody MovimientoRequest request) {
        MovimientoRegistrado registrado =
                registrar.registrar(mapper.aComando(request), UUID.fromString(claveIdempotencia));
        MovimientoResultado movimiento = registrado.movimiento();
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.created(URI.create(RUTA + movimiento.movimientoId()));
        if (registrado.repetido()) {
            respuesta.header(IDEMPOTENT_REPLAYED, "true");
        }
        return respuesta.body(mapper.aRespuesta(movimiento));
    }

    /**
     * Lista movimientos paginados.
     *
     * @param numeroCuenta cuenta (opcional)
     * @param fechaInicio primer dia, inclusive (opcional)
     * @param fechaFin ultimo dia, inclusive (opcional)
     * @param pageable pagina; orden permitido: {@code fecha}, {@code valor}
     * @return pagina de movimientos
     */
    @GetMapping
    @Operation(
            summary = "Listar movimientos",
            description = "ADMIN ve todos; un cliente solo los de sus cuentas. Fechas en formato AAAA-MM-DD.")
    public PaginaResponse<MovimientoResponse> listar(
            @RequestParam(required = false)
                    @Pattern(regexp = Patrones.NUMERO_CUENTA, message = Patrones.FORMATO_INVALIDO)
                    String numeroCuenta,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @ParameterObject @PageableDefault(size = 20, sort = "fecha", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        if (fechaInicio != null && fechaFin != null && fechaFin.isBefore(fechaInicio)) {
            throw new SolicitudInvalidaException(
                    ErrorCodes.SOLICITUD_INVALIDA, "fechaFin no puede ser anterior a fechaInicio");
        }
        Pageable seguro = PaginacionSegura.validar(pageable, ORDEN_PERMITIDO, maxPageSize);
        Sort.Order orden = seguro.getSort().stream().findFirst().orElse(Sort.Order.desc("fecha"));
        FiltroMovimientos filtro = new FiltroMovimientos(
                numeroCuenta == null ? null : new NumeroCuenta(numeroCuenta),
                null,
                inicioDe(fechaInicio),
                inicioDe(fechaFin == null ? null : fechaFin.plusDays(1)));
        return mapper.aPagina(
                consultar.listar(
                        filtro,
                        new SolicitudPagina(
                                seguro.getPageNumber(),
                                seguro.getPageSize(),
                                orden.getProperty(),
                                orden.isAscending())),
                mapper::aRespuesta);
    }

    /**
     * Consulta un movimiento.
     *
     * @param movimientoId identificador
     * @return movimiento
     */
    @GetMapping("/{movimientoId}")
    @Operation(summary = "Consultar un movimiento", description = "ADMIN o el titular; otro cliente recibe 404.")
    public MovimientoResponse obtener(@PathVariable String movimientoId) {
        return mapper.aRespuesta(consultar.obtener(MovimientoId.de(movimientoId)));
    }

    /**
     * Reemplaza la descripcion de un movimiento.
     *
     * @param movimientoId identificador
     * @param request descripcion nueva
     * @return movimiento actualizado
     */
    @PutMapping(path = "/{movimientoId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(ADMIN)
    @Operation(
            summary = "Actualizar un movimiento",
            description = "Solo ADMIN y solo la descripcion. Valor, saldo y fecha se corrigen con un reverso.")
    public MovimientoResponse reemplazar(
            @PathVariable String movimientoId, @Valid @RequestBody MovimientoActualizarRequest request) {
        return mapper.aRespuesta(
                actualizar.actualizarDescripcion(MovimientoId.de(movimientoId), request.descripcion()));
    }

    /**
     * Modifica la descripcion de un movimiento.
     *
     * @param movimientoId identificador
     * @param request descripcion nueva
     * @return movimiento actualizado
     */
    @PatchMapping(
            path = "/{movimientoId}",
            consumes = {MediaType.APPLICATION_JSON_VALUE, MERGE_PATCH})
    @PreAuthorize(ADMIN)
    @Operation(summary = "Modificar un movimiento", description = "Solo ADMIN y solo la descripcion.")
    public MovimientoResponse modificar(
            @PathVariable String movimientoId, @Valid @RequestBody MovimientoActualizarRequest request) {
        return reemplazar(movimientoId, request);
    }

    /**
     * Revierte un movimiento con un movimiento compensatorio del valor opuesto.
     *
     * @param movimientoId movimiento a revertir
     * @return 201 con el reverso
     */
    @PostMapping("/{movimientoId}/reverso")
    @PreAuthorize(ADMIN)
    @Operation(
            summary = "Revertir un movimiento",
            description = "Solo ADMIN. Un movimiento admite un unico reverso; revertir un deposito exige saldo.")
    public ResponseEntity<MovimientoResponse> revertir(@PathVariable String movimientoId) {
        MovimientoResultado reverso = revertir.revertir(MovimientoId.de(movimientoId));
        return ResponseEntity.created(URI.create(RUTA + reverso.movimientoId())).body(mapper.aRespuesta(reverso));
    }

    private Instant inicioDe(LocalDate dia) {
        return dia == null ? null : dia.atStartOfDay(zona).toInstant();
    }
}
