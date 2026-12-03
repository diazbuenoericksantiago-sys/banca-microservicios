package com.banca.cuenta.infrastructure.adapter.out.persistence;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Purga periodica de claves de idempotencia y eventos procesados vencidos. */
@Component
public class LimpiezaProgramada {

    private static final Logger LOG = LoggerFactory.getLogger(LimpiezaProgramada.class);

    private final IdempotenciaJpaRepository idempotencia;
    private final EventoProcesadoJpaRepository procesados;
    private final Clock clock;
    private final Duration retencionIdempotencia;
    private final Duration retencionEventos;

    /**
     * Crea la tarea.
     *
     * @param idempotencia solicitudes procesadas
     * @param procesados eventos procesados
     * @param clock reloj del sistema
     * @param retencionIdempotencia vigencia de una {@code Idempotency-Key}
     * @param retencionEventos tiempo que se recuerdan los eventos consumidos
     */
    public LimpiezaProgramada(
            IdempotenciaJpaRepository idempotencia,
            EventoProcesadoJpaRepository procesados,
            Clock clock,
            @Value("${banca.cuenta.idempotencia.retencion:PT24H}") Duration retencionIdempotencia,
            @Value("${banca.cuenta.eventos.retencion:P7D}") Duration retencionEventos) {
        this.idempotencia = idempotencia;
        this.procesados = procesados;
        this.clock = clock;
        this.retencionIdempotencia = retencionIdempotencia;
        this.retencionEventos = retencionEventos;
    }

    /**
     * Elimina los registros vencidos.
     *
     * @return cantidad total eliminada
     */
    @Scheduled(cron = "${banca.cuenta.limpieza-cron:0 15 3 * * *}")
    @Transactional
    public int limpiar() {
        Instant ahora = clock.instant();
        int claves = idempotencia.eliminarAntesDe(ahora.minus(retencionIdempotencia));
        int eventos = procesados.eliminarAntesDe(ahora.minus(retencionEventos));
        LOG.info("Limpieza: {} claves de idempotencia y {} eventos procesados eliminados", claves, eventos);
        return claves + eventos;
    }
}
