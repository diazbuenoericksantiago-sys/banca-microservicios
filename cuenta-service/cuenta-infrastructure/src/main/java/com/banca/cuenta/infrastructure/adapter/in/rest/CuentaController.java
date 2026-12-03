package com.banca.cuenta.infrastructure.adapter.in.rest;

import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.in.AbrirCuentaUseCase;
import com.banca.cuenta.application.port.in.ActualizarCuentaUseCase;
import com.banca.cuenta.application.port.in.ConsultarCuentaUseCase;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaActualizarRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaCrearRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaModificarRequest;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.CuentaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.PaginaResponse;
import com.banca.cuenta.infrastructure.adapter.in.rest.dto.Patrones;
import com.banca.platform.config.ChassisProperties;
import com.banca.platform.web.PaginacionSegura;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.Set;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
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
 * API de cuentas (F1: crear, consultar y actualizar; no hay eliminacion).
 *
 * <p>La gestion requiere rol ADMIN. Un cliente solo ve sus propias cuentas: una cuenta ajena responde 404.
 * El saldo inicial no es editable y el saldo disponible solo cambia con movimientos.
 */
@RestController
@RequestMapping("/api/cuentas")
@Tag(name = "Cuentas", description = "Gestion de cuentas")
public class CuentaController {

    private static final Set<String> ORDEN_PERMITIDO = Set.of("numeroCuenta", "creadoEn");
    private static final String ADMIN = "hasRole('ADMIN')";
    private static final String MERGE_PATCH = "application/merge-patch+json";

    private final AbrirCuentaUseCase abrir;
    private final ConsultarCuentaUseCase consultar;
    private final ActualizarCuentaUseCase actualizar;
    private final CuentaRestMapper mapper;
    private final int maxPageSize;

    /**
     * Crea el controlador.
     *
     * @param abrir alta
     * @param consultar consultas
     * @param actualizar modificaciones
     * @param mapper traductor de DTO
     * @param properties propiedades del chassis (limite de pagina)
     */
    public CuentaController(
            AbrirCuentaUseCase abrir,
            ConsultarCuentaUseCase consultar,
            ActualizarCuentaUseCase actualizar,
            CuentaRestMapper mapper,
            ChassisProperties properties) {
        this.abrir = abrir;
        this.consultar = consultar;
        this.actualizar = actualizar;
        this.mapper = mapper;
        this.maxPageSize = properties.web().maxPageSize();
    }

    /**
     * Abre una cuenta.
     *
     * @param request datos de la cuenta
     * @return 201 con la cuenta y su ubicacion
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(ADMIN)
    @Operation(
            summary = "Crear una cuenta",
            description = "Solo ADMIN. El cliente debe existir y estar activo (consistencia eventual: si su alta aun "
                    + "no llego por eventos se responde 422 CLIENTE_NO_DISPONIBLE).")
    public ResponseEntity<CuentaResponse> crear(@Valid @RequestBody CuentaCrearRequest request) {
        CuentaResultado resultado = abrir.abrir(mapper.aComando(request));
        return ResponseEntity.created(
                        URI.create("/api/cuentas/" + resultado.numero().valor()))
                .eTag(Etags.de(resultado.version()))
                .body(mapper.aRespuesta(resultado));
    }

    /**
     * Lista cuentas paginadas.
     *
     * @param clienteId titular (solo ADMIN; un cliente siempre ve las suyas)
     * @param pageable pagina; orden permitido: {@code numeroCuenta}, {@code creadoEn}
     * @return pagina de cuentas
     */
    @GetMapping
    @Operation(
            summary = "Listar cuentas",
            description = "ADMIN ve todas o filtra por clienteId; un cliente solo ve las suyas.")
    public PaginaResponse<CuentaResponse> listar(
            @RequestParam(required = false) @Pattern(regexp = Patrones.UUID, message = Patrones.FORMATO_INVALIDO)
                    String clienteId,
            @ParameterObject @PageableDefault(size = 20, sort = "numeroCuenta") Pageable pageable) {
        Pageable seguro = PaginacionSegura.validar(pageable, ORDEN_PERMITIDO, maxPageSize);
        Sort.Order orden = seguro.getSort().stream().findFirst().orElse(Sort.Order.asc("numeroCuenta"));
        ClienteId titular = clienteId == null ? null : ClienteId.de(clienteId);
        return mapper.aPagina(
                consultar.listar(
                        titular,
                        new SolicitudPagina(
                                seguro.getPageNumber(),
                                seguro.getPageSize(),
                                orden.getProperty(),
                                orden.isAscending())),
                mapper::aRespuesta);
    }

    /**
     * Consulta una cuenta.
     *
     * @param numeroCuenta numero de cuenta
     * @return cuenta
     */
    @GetMapping("/{numeroCuenta}")
    @Operation(summary = "Consultar una cuenta", description = "ADMIN o el titular; otro cliente recibe 404.")
    public ResponseEntity<CuentaResponse> obtener(@PathVariable String numeroCuenta) {
        return conEtag(consultar.obtener(CuentaRestMapper.numeroDeRuta(numeroCuenta)));
    }

    /**
     * Reemplaza los datos editables de una cuenta.
     *
     * @param numeroCuenta numero de cuenta
     * @param ifMatch version leida previamente (opcional)
     * @param request tipo y estado
     * @return cuenta actualizada
     */
    @PutMapping(path = "/{numeroCuenta}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(ADMIN)
    @Operation(summary = "Actualizar una cuenta", description = "Solo ADMIN. Admite If-Match.")
    public ResponseEntity<CuentaResponse> reemplazar(
            @PathVariable String numeroCuenta,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody CuentaActualizarRequest request) {
        return conEtag(actualizar.actualizar(
                CuentaRestMapper.numeroDeRuta(numeroCuenta), mapper.aComando(request), Etags.versionEsperada(ifMatch)));
    }

    /**
     * Modifica parcialmente una cuenta.
     *
     * @param numeroCuenta numero de cuenta
     * @param ifMatch version leida previamente (opcional)
     * @param request campos a modificar
     * @return cuenta actualizada
     */
    @PatchMapping(
            path = "/{numeroCuenta}",
            consumes = {MediaType.APPLICATION_JSON_VALUE, MERGE_PATCH})
    @PreAuthorize(ADMIN)
    @Operation(summary = "Modificar una cuenta", description = "Solo ADMIN. Cambia tipo y/o estado. Admite If-Match.")
    public ResponseEntity<CuentaResponse> modificar(
            @PathVariable String numeroCuenta,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody CuentaModificarRequest request) {
        return conEtag(actualizar.actualizar(
                CuentaRestMapper.numeroDeRuta(numeroCuenta), mapper.aComando(request), Etags.versionEsperada(ifMatch)));
    }

    private ResponseEntity<CuentaResponse> conEtag(CuentaResultado resultado) {
        return ResponseEntity.ok().eTag(Etags.de(resultado.version())).body(mapper.aRespuesta(resultado));
    }
}
