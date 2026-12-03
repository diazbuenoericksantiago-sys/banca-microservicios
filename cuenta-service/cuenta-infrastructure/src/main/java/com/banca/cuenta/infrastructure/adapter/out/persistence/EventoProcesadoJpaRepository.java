package com.banca.cuenta.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla {@code evento_procesado}. */
public interface EventoProcesadoJpaRepository extends JpaRepository<EventoProcesadoEntity, UUID> {

    /**
     * Inserta el id del evento si no existe. Es atomico aun con consumidores concurrentes.
     *
     * @param eventoId id del evento
     * @param ahora instante del procesamiento
     * @return 1 si se inserto; 0 si ya existia
     */
    @Modifying
    @Query(
            value = "INSERT INTO evento_procesado (evento_id, procesado_en) VALUES (:eventoId, :ahora) "
                    + "ON CONFLICT (evento_id) DO NOTHING",
            nativeQuery = true)
    int registrar(@Param("eventoId") UUID eventoId, @Param("ahora") Instant ahora);

    /**
     * Elimina registros vencidos.
     *
     * @param limite instante de corte
     * @return filas eliminadas
     */
    @Modifying
    @Query("DELETE FROM EventoProcesadoEntity e WHERE e.procesadoEn < :limite")
    int eliminarAntesDe(@Param("limite") Instant limite);
}
