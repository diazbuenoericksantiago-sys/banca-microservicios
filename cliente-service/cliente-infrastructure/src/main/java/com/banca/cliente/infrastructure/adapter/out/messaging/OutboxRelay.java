package com.banca.cliente.infrastructure.adapter.out.messaging;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publica en Kafka los eventos pendientes del outbox.
 *
 * <ul>
 *   <li>Cada ciclo toma un lote con {@code FOR UPDATE SKIP LOCKED}, lo envia y lo marca como publicado en la
 *       misma transaccion.
 *   <li>El envio pasa por un circuit breaker: con Kafka caido los ciclos terminan de inmediato y los eventos se
 *       acumulan en el outbox sin perderse.
 *   <li>Ante un fallo se detiene el lote para no adelantar eventos posteriores del mismo cliente.
 *   <li>La entrega es "al menos una vez": el consumidor es idempotente.
 * </ul>
 */
public class OutboxRelay {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxJpaRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transaccion;
    private final CircuitBreaker circuitBreaker;
    private final Configuracion configuracion;
    private final Clock clock;

    /**
     * Crea el relay.
     *
     * @param outbox repositorio del outbox
     * @param kafka productor Kafka
     * @param transaccion plantilla transaccional
     * @param circuitBreaker circuit breaker del broker
     * @param configuracion topico, lote y tiempos
     * @param clock reloj del sistema
     */
    public OutboxRelay(
            OutboxJpaRepository outbox,
            KafkaTemplate<String, String> kafka,
            TransactionTemplate transaccion,
            CircuitBreaker circuitBreaker,
            Configuracion configuracion,
            Clock clock) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.transaccion = transaccion;
        this.circuitBreaker = circuitBreaker;
        this.configuracion = configuracion;
        this.clock = clock;
    }

    /**
     * Publica un lote de eventos pendientes.
     *
     * @return cantidad de eventos publicados
     */
    @Scheduled(fixedDelayString = "${banca.cliente.outbox.intervalo:PT1S}")
    public int publicarPendientes() {
        return Objects.requireNonNullElse(transaccion.execute(estado -> publicarLote()), 0);
    }

    /**
     * Elimina los eventos publicados que superaron el periodo de retencion.
     *
     * @return cantidad eliminada
     */
    @Scheduled(cron = "${banca.cliente.outbox.limpieza-cron:0 0 3 * * *}")
    public int limpiarPublicados() {
        return Objects.requireNonNullElse(
                transaccion.execute(estado ->
                        outbox.eliminarPublicadosAntesDe(clock.instant().minus(configuracion.retencion()))),
                0);
    }

    private int publicarLote() {
        List<OutboxEventoEntity> pendientes = outbox.bloquearPendientes(configuracion.lote());
        int publicados = 0;
        for (OutboxEventoEntity evento : pendientes) {
            try {
                circuitBreaker.executeCallable(() -> enviar(evento));
                evento.marcarPublicado(clock.instant());
                publicados++;
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                evento.registrarFallo();
                LOG.warn(
                        "No se pudo publicar el evento {} del outbox; se reintentara: {}",
                        evento.getId(),
                        e.toString());
                break;
            }
        }
        return publicados;
    }

    private Object enviar(OutboxEventoEntity evento) throws Exception {
        ProducerRecord<String, String> registro = new ProducerRecord<>(
                configuracion.topico(), evento.getAgregadoId().toString(), evento.getPayload());
        registro.headers().add("content-type", "application/cloudevents+json".getBytes(StandardCharsets.UTF_8));
        registro.headers().add("ce_type", evento.getTipo().getBytes(StandardCharsets.UTF_8));
        registro.headers().add("ce_id", evento.getId().toString().getBytes(StandardCharsets.UTF_8));
        return kafka.send(registro).get(configuracion.timeout().toMillis(), TimeUnit.MILLISECONDS);
    }

    /**
     * Parametros del relay.
     *
     * @param topico topico de destino
     * @param lote eventos por ciclo
     * @param timeout espera maxima por la confirmacion del broker
     * @param retencion tiempo que se conservan los eventos publicados
     */
    public record Configuracion(String topico, int lote, Duration timeout, Duration retencion) {}
}
