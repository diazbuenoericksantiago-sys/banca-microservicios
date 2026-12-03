package com.banca.cuenta.infrastructure.adapter.out.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla {@code idempotencia}. */
public interface IdempotenciaJpaRepository extends JpaRepository<IdempotenciaEntity, IdempotenciaEntity.Clave> {

    /**
     * Elimina registros vencidos.
     *
     * @param limite instante de corte
     * @return filas eliminadas
     */
    @Modifying
    @Query("DELETE FROM IdempotenciaEntity i WHERE i.creadoEn < :limite")
    int eliminarAntesDe(@Param("limite") Instant limite);
}
