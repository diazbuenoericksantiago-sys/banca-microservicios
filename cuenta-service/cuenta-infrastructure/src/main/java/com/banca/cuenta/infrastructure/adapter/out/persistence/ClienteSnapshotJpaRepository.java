package com.banca.cuenta.infrastructure.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a la tabla {@code cliente_snapshot}. */
public interface ClienteSnapshotJpaRepository extends JpaRepository<ClienteSnapshotEntity, UUID> {}
