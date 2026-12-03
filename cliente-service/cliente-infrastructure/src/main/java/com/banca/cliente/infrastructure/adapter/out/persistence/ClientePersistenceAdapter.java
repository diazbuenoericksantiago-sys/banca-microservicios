package com.banca.cliente.infrastructure.adapter.out.persistence;

import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.application.port.out.ClienteRepositoryPort;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.Identificacion;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** Adaptador de persistencia de clientes sobre JPA. */
@Component
public class ClientePersistenceAdapter implements ClienteRepositoryPort {

    /** Propiedades de orden expuestas por la API y su propiedad JPA (lista blanca). */
    static final Map<String, String> ORDEN = Map.of("nombre", "nombre", "creadoEn", "creadoEn");

    private static final String ORDEN_POR_DEFECTO = "nombre";

    private final ClienteJpaRepository repository;
    private final ClientePersistenceMapper mapper;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio Spring Data
     * @param mapper traductor entidad/agregado
     */
    public ClientePersistenceAdapter(ClienteJpaRepository repository, ClientePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Sincroniza con la base de datos de inmediato ({@code flush}) para obtener la version asignada y detectar
     * conflictos de unicidad dentro de la misma transaccion.
     */
    @Override
    public Cliente guardar(Cliente cliente) {
        ClienteEntity entity =
                repository.findByClienteId(cliente.getClienteId().valor()).orElseGet(ClienteEntity::new);
        mapper.copiar(cliente, entity);
        return mapper.aDominio(repository.saveAndFlush(entity));
    }

    @Override
    public Optional<Cliente> buscarPorId(ClienteId clienteId) {
        return repository.findByClienteId(clienteId.valor()).map(mapper::aDominio);
    }

    @Override
    public Optional<Cliente> buscarPorIdentificacion(Identificacion identificacion) {
        return repository.findByIdentificacion(identificacion.valor()).map(mapper::aDominio);
    }

    @Override
    public boolean existePorIdentificacion(Identificacion identificacion) {
        return repository.existsByIdentificacion(identificacion.valor());
    }

    @Override
    public Pagina<Cliente> listar(SolicitudPagina solicitud) {
        String propiedad = ORDEN.getOrDefault(solicitud.ordenarPor(), ORDEN_POR_DEFECTO);
        Sort.Direction direccion = solicitud.ascendente() ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort orden = Sort.by(direccion, propiedad).and(Sort.by("id"));
        Page<ClienteEntity> pagina =
                repository.findByEliminadoEnIsNull(PageRequest.of(solicitud.numero(), solicitud.tamano(), orden));
        return new Pagina<>(
                pagina.map(mapper::aDominio).getContent(),
                solicitud.numero(),
                solicitud.tamano(),
                pagina.getTotalElements());
    }
}
