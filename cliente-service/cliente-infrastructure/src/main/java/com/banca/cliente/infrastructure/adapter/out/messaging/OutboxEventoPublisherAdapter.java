package com.banca.cliente.infrastructure.adapter.out.messaging;

import com.banca.cliente.application.port.out.EventoPublisherPort;
import com.banca.cliente.domain.event.ClienteEvento;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publica eventos escribiendolos en el outbox (patron Transactional Outbox).
 *
 * <p>Exige una transaccion activa: si no la hay, falla en lugar de escribir un evento desacoplado de su cambio.
 */
@Component
public class OutboxEventoPublisherAdapter implements EventoPublisherPort {

    private final OutboxJpaRepository outbox;
    private final CloudEventMapper mapper;

    /**
     * Crea el adaptador.
     *
     * @param outbox repositorio del outbox
     * @param mapper serializador CloudEvents
     */
    public OutboxEventoPublisherAdapter(OutboxJpaRepository outbox, CloudEventMapper mapper) {
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publicar(List<ClienteEvento> eventos) {
        outbox.saveAll(eventos.stream().map(mapper::aOutbox).toList());
    }
}
