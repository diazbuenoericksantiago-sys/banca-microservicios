package com.banca.cliente.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio Spring Data de operadores. */
public interface OperadorJpaRepository extends JpaRepository<OperadorEntity, UUID> {

    /**
     * Busca por usuario.
     *
     * @param usuario nombre de usuario
     * @return operador, si existe
     */
    Optional<OperadorEntity> findByUsuario(String usuario);
}
