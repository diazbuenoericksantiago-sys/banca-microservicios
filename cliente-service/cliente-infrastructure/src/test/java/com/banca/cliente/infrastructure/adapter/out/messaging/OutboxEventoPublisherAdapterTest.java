package com.banca.cliente.infrastructure.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.event.ClienteEliminado;
import com.banca.cliente.domain.model.ClienteId;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class OutboxEventoPublisherAdapterTest {

    @Test
    void escribeCadaEventoEnElOutboxEnOrden() {
        OutboxJpaRepository outbox = mock(OutboxJpaRepository.class);
        OutboxEventoPublisherAdapter adapter = new OutboxEventoPublisherAdapter(
                outbox, new CloudEventMapper(JsonMapper.builder().build()));
        ClienteId id = ClienteId.nuevo();
        Instant ahora = Instant.now();

        adapter.publicar(List.of(
                new ClienteCreado(UUID.randomUUID(), id, "Jose Lema", true, 0, ahora),
                new ClienteEliminado(UUID.randomUUID(), id, "Jose Lema", false, 1, ahora)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<OutboxEventoEntity>> filas = ArgumentCaptor.forClass(List.class);
        verify(outbox).saveAll(filas.capture());
        assertThat(filas.getValue())
                .extracting(OutboxEventoEntity::getTipo)
                .containsExactly(CloudEventMapper.TIPO_CREADO, CloudEventMapper.TIPO_ELIMINADO);
    }
}
