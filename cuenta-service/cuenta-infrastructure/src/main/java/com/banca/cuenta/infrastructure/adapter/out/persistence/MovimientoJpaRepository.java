package com.banca.cuenta.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Acceso a la tabla {@code movimiento}. La cuenta se carga en la misma consulta para evitar N+1. */
public interface MovimientoJpaRepository
        extends JpaRepository<MovimientoEntity, Long>, JpaSpecificationExecutor<MovimientoEntity> {

    /**
     * Busca por identificador publico.
     *
     * @param movimientoId identificador
     * @return movimiento con su cuenta
     */
    @EntityGraph(attributePaths = "cuenta")
    Optional<MovimientoEntity> findByMovimientoId(UUID movimientoId);

    /**
     * Indica si un movimiento ya fue revertido.
     *
     * @param reversoDe movimiento original
     * @return {@code true} si tiene reverso
     */
    boolean existsByReversoDe(UUID reversoDe);

    @Override
    @EntityGraph(attributePaths = "cuenta")
    Page<MovimientoEntity> findAll(Specification<MovimientoEntity> especificacion, Pageable pageable);
}
