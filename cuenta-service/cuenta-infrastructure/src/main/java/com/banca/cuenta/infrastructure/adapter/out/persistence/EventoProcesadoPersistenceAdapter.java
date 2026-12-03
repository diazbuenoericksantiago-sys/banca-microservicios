package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.application.port.out.EventoProcesadoPort;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Adaptador del registro de eventos consumidos. */
@Component
public class EventoProcesadoPersistenceAdapter implements EventoProcesadoPort {

    private final EventoProcesadoJpaRepository repository;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio Spring Data
     */
    public EventoProcesadoPersistenceAdapter(EventoProcesadoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean registrar(UUID eventoId, Instant ahora) {
        return repository.registrar(eventoId, ahora) == 1;
    }
}
