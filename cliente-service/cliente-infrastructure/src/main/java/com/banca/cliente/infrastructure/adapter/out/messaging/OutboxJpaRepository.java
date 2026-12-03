package com.banca.cliente.infrastructure.adapter.out.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso al outbox. Las consultas son constantes y parametrizadas. */
public interface OutboxJpaRepository extends JpaRepository<OutboxEventoEntity, UUID> {

    /**
     * Toma un lote de eventos pendientes bloqueandolos para esta transaccion.
     *
     * <p>{@code FOR UPDATE SKIP LOCKED} permite que varias replicas publiquen en paralelo sin tomar los mismos
     * eventos y sin un lock distribuido adicional.
     *
     * @param lote tamano maximo del lote
     * @return eventos pendientes, del mas antiguo al mas reciente
     */
    @Query(
            value = "SELECT * FROM outbox_evento WHERE publicado_en IS NULL ORDER BY creado_en LIMIT :lote "
                    + "FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    List<OutboxEventoEntity> bloquearPendientes(@Param("lote") int lote);

    /**
     * Elimina los eventos ya publicados anteriores a un instante.
     *
     * @param limite instante limite
     * @return cantidad eliminada
     */
    @Modifying
    @Query("DELETE FROM OutboxEventoEntity e WHERE e.publicadoEn < :limite")
    int eliminarPublicadosAntesDe(@Param("limite") Instant limite);
}
