package com.banca.cliente.infrastructure.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.model.ClienteId;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

class OutboxRelayTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private static final OutboxRelay.Configuracion CONFIG =
            new OutboxRelay.Configuracion("clientes.v1.eventos", 10, Duration.ofSeconds(1), Duration.ofDays(7));

    private final OutboxJpaRepository outbox = mock(OutboxJpaRepository.class);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);

    private final CircuitBreaker circuitBreaker = CircuitBreaker.ofDefaults("kafka-outbox");
    private final CloudEventMapper mapper =
            new CloudEventMapper(JsonMapper.builder().build());
    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager transacciones = mock(PlatformTransactionManager.class);
        when(transacciones.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        relay = new OutboxRelay(
                outbox,
                kafka,
                new TransactionTemplate(transacciones),
                circuitBreaker,
                CONFIG,
                Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @AfterEach
    void limpiarInterrupcion() {
        Thread.interrupted();
    }

    private OutboxEventoEntity pendiente() {
        return mapper.aOutbox(new ClienteCreado(UUID.randomUUID(), ClienteId.nuevo(), "Jose Lema", true, 0, AHORA));
    }

    @SuppressWarnings("unchecked")
    private static CompletableFuture<SendResult<String, String>> confirmado() {
        return CompletableFuture.completedFuture(mock(SendResult.class));
    }

    @Test
    void publicaElLoteConLlaveDeClienteYEncabezadosCloudEvents() {
        OutboxEventoEntity primero = pendiente();
        OutboxEventoEntity segundo = pendiente();
        when(outbox.bloquearPendientes(10)).thenReturn(List.of(primero, segundo));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(confirmado());

        assertThat(relay.publicarPendientes()).isEqualTo(2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<ProducerRecord<String, String>> registros = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka, times(2)).send(registros.capture());
        ProducerRecord<String, String> registro = registros.getAllValues().getFirst();
        assertThat(registro.topic()).isEqualTo("clientes.v1.eventos");
        assertThat(registro.key()).isEqualTo(primero.getAgregadoId().toString());
        assertThat(registro.value()).isEqualTo(primero.getPayload());
        assertThat(new String(registro.headers().lastHeader("ce_type").value()))
                .isEqualTo(CloudEventMapper.TIPO_CREADO);
        assertThat(primero.getPublicadoEn()).isEqualTo(AHORA);
        assertThat(segundo.getPublicadoEn()).isEqualTo(AHORA);
    }

    @Test
    void conKafkaCaidoDetieneElLoteYConservaLosEventosPendientes() {
        OutboxEventoEntity primero = pendiente();
        OutboxEventoEntity segundo = pendiente();
        when(outbox.bloquearPendientes(10)).thenReturn(List.of(primero, segundo));
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker no disponible")));

        assertThat(relay.publicarPendientes()).isZero();

        verify(kafka, times(1)).send(any(ProducerRecord.class));
        assertThat(primero.getPublicadoEn()).isNull();
        assertThat(primero.getIntentos()).isEqualTo(1);
        assertThat(segundo.getIntentos()).isZero();
    }

    @Test
    void conElCircuitoAbiertoNoIntentaPublicar() {
        circuitBreaker.transitionToOpenState();
        when(outbox.bloquearPendientes(10)).thenReturn(List.of(pendiente()));

        assertThat(relay.publicarPendientes()).isZero();

        verifyNoInteractions(kafka);
    }

    @Test
    void restableceLaInterrupcionDelHilo() {
        when(outbox.bloquearPendientes(10)).thenReturn(List.of(pendiente()));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(new CompletableFuture<>() {
            @Override
            public SendResult<String, String> get(long timeout, TimeUnit unit) throws InterruptedException {
                throw new InterruptedException("apagado");
            }
        });

        assertThat(relay.publicarPendientes()).isZero();

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }

    @Test
    void eliminaLosEventosPublicadosFueraDeRetencion() {
        when(outbox.eliminarPublicadosAntesDe(AHORA.minus(Duration.ofDays(7)))).thenReturn(5);

        assertThat(relay.limpiarPublicados()).isEqualTo(5);
    }
}
