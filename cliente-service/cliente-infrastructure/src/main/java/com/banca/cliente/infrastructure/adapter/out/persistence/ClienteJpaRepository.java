package com.banca.cliente.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio Spring Data de clientes. Solo consultas derivadas: siempre parametrizadas. */
public interface ClienteJpaRepository extends JpaRepository<ClienteEntity, Long> {

    /**
     * Busca por identificador publico.
     *
     * @param clienteId UUID publico
     * @return cliente, si existe
     */
    Optional<ClienteEntity> findByClienteId(UUID clienteId);

    /**
     * Busca por identificacion.
     *
     * @param identificacion cedula o RUC
     * @return cliente, si existe
     */
    Optional<ClienteEntity> findByIdentificacion(String identificacion);

    /**
     * Indica si la identificacion existe.
     *
     * @param identificacion cedula o RUC
     * @return {@code true} si existe
     */
    boolean existsByIdentificacion(String identificacion);

    /**
     * Lista los clientes no eliminados.
     *
     * @param pageable pagina y orden
     * @return pagina
     */
    Page<ClienteEntity> findByEliminadoEnIsNull(Pageable pageable);
}
