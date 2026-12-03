package com.banca.cliente.infrastructure.adapter.in.rest;

import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.application.port.in.ActualizarClienteUseCase;
import com.banca.cliente.application.port.in.ConsultarClienteUseCase;
import com.banca.cliente.application.port.in.CrearClienteUseCase;
import com.banca.cliente.application.port.in.EliminarClienteUseCase;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteCrearRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteModificarRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteReemplazarRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteResponse;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.PaginaResponse;
import com.banca.platform.config.ChassisProperties;
import com.banca.platform.web.PaginacionSegura;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de clientes (F1: CRUD).
 *
 * <p>Las operaciones de gestion requieren rol ADMIN; un cliente solo puede consultar y modificar sus propios
 * datos de contacto. Las respuestas incluyen {@code ETag} para control de concurrencia con {@code If-Match}.
 */
@RestController
@RequestMapping("/api/clientes")
@Tag(name = "Clientes", description = "Gestion de clientes")
public class ClienteController {

    private static final Set<String> ORDEN_PERMITIDO = Set.of("nombre", "creadoEn");
    private static final String ADMIN = "hasRole('ADMIN')";
    private static final String MERGE_PATCH = "application/merge-patch+json";

    private final CrearClienteUseCase crear;
    private final ConsultarClienteUseCase consultar;
    private final ActualizarClienteUseCase actualizar;
    private final EliminarClienteUseCase eliminar;
    private final ClienteRestMapper mapper;
    private final int maxPageSize;

    /**
     * Crea el controlador.
     *
     * @param crear alta
     * @param consultar consultas
     * @param actualizar modificaciones
     * @param eliminar baja logica
     * @param mapper traductor de DTO
     * @param properties propiedades del chassis (limite de pagina)
     */
    public ClienteController(
            CrearClienteUseCase crear,
            ConsultarClienteUseCase consultar,
            ActualizarClienteUseCase actualizar,
            EliminarClienteUseCase eliminar,
            ClienteRestMapper mapper,
            ChassisProperties properties) {
        this.crear = crear;
        this.consultar = consultar;
        this.actualizar = actualizar;
        this.eliminar = eliminar;
        this.mapper = mapper;
        this.maxPageSize = properties.web().maxPageSize();
    }

    /**
     * Registra un cliente.
     *
     * @param request datos del cliente
     * @return 201 con el cliente y su ubicacion
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(ADMIN)
    @Operation(summary = "Registrar un cliente", description = "Solo ADMIN. Publica el evento ClienteCreado.")
    public ResponseEntity<ClienteResponse> crear(@Valid @RequestBody ClienteCrearRequest request) {
        ClienteResultado resultado = crear.crear(mapper.aComando(request));
        return ResponseEntity.created(URI.create("/api/clientes/" + resultado.clienteId()))
                .eTag(Etags.de(resultado.version()))
                .body(mapper.aRespuesta(resultado));
    }

    /**
     * Lista clientes paginados.
     *
     * @param pageable pagina; orden permitido: {@code nombre}, {@code creadoEn}
     * @return pagina de clientes
     */
    @GetMapping
    @PreAuthorize(ADMIN)
    @Operation(summary = "Listar clientes", description = "Solo ADMIN. Orden permitido: nombre, creadoEn.")
    public PaginaResponse<ClienteResponse> listar(
            @ParameterObject @PageableDefault(size = 20, sort = "nombre") Pageable pageable) {
        Pageable seguro = PaginacionSegura.validar(pageable, ORDEN_PERMITIDO, maxPageSize);
        Sort.Order orden = seguro.getSort().stream().findFirst().orElse(Sort.Order.asc("nombre"));
        Pagina<ClienteResultado> pagina = consultar.listar(new SolicitudPagina(
                seguro.getPageNumber(), seguro.getPageSize(), orden.getProperty(), orden.isAscending()));
        return new PaginaResponse<>(
                pagina.contenido().stream().map(mapper::aRespuesta).toList(),
                pagina.numero(),
                pagina.tamano(),
                pagina.totalElementos(),
                pagina.totalPaginas());
    }

    /**
     * Datos del cliente autenticado.
     *
     * @return cliente
     */
    @GetMapping("/me")
    @Operation(summary = "Consultar mis datos")
    public ResponseEntity<ClienteResponse> me() {
        return conEtag(consultar.obtenerPropio());
    }

    /**
     * Consulta un cliente.
     *
     * @param clienteId identificador publico
     * @return cliente
     */
    @GetMapping("/{clienteId}")
    @Operation(summary = "Consultar un cliente", description = "ADMIN o el propio cliente; otro cliente recibe 404.")
    public ResponseEntity<ClienteResponse> obtener(@PathVariable String clienteId) {
        return conEtag(consultar.obtener(ClienteId.de(clienteId)));
    }

    /**
     * Reemplaza los datos de un cliente.
     *
     * @param clienteId identificador publico
     * @param ifMatch version leida previamente (opcional)
     * @param request datos completos
     * @return cliente actualizado
     */
    @PutMapping(path = "/{clienteId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(ADMIN)
    @Operation(summary = "Reemplazar un cliente", description = "Solo ADMIN. Admite If-Match.")
    public ResponseEntity<ClienteResponse> reemplazar(
            @PathVariable String clienteId,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody ClienteReemplazarRequest request) {
        return conEtag(actualizar.actualizar(
                ClienteId.de(clienteId), mapper.aComando(request), Etags.versionEsperada(ifMatch)));
    }

    /**
     * Modifica parcialmente un cliente.
     *
     * @param clienteId identificador publico
     * @param ifMatch version leida previamente (opcional)
     * @param request campos a modificar
     * @return cliente actualizado
     */
    @PatchMapping(
            path = "/{clienteId}",
            consumes = {MediaType.APPLICATION_JSON_VALUE, MERGE_PATCH})
    @Operation(
            summary = "Modificar un cliente",
            description = "ADMIN cualquier dato; el propio cliente solo direccion, telefono y contrasena.")
    public ResponseEntity<ClienteResponse> modificar(
            @PathVariable String clienteId,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody ClienteModificarRequest request) {
        return conEtag(actualizar.actualizar(
                ClienteId.de(clienteId), mapper.aComando(request), Etags.versionEsperada(ifMatch)));
    }

    /**
     * Elimina logicamente un cliente.
     *
     * @param clienteId identificador publico
     * @param ifMatch version leida previamente (opcional)
     * @return 204
     */
    @DeleteMapping("/{clienteId}")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Eliminar un cliente", description = "Solo ADMIN. Eliminacion logica + ClienteEliminado.")
    public ResponseEntity<Void> eliminar(
            @PathVariable String clienteId,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        eliminar.eliminar(ClienteId.de(clienteId), Etags.versionEsperada(ifMatch));
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ClienteResponse> conEtag(ClienteResultado resultado) {
        return ResponseEntity.ok().eTag(Etags.de(resultado.version())).body(mapper.aRespuesta(resultado));
    }
}
