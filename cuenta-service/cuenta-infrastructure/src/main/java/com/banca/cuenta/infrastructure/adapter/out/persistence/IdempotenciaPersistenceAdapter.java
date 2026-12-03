package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.application.model.RegistroIdempotencia;
import com.banca.cuenta.application.port.out.IdempotenciaPort;
import com.banca.cuenta.domain.model.MovimientoId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Adaptador de las claves de idempotencia. */
@Component
public class IdempotenciaPersistenceAdapter implements IdempotenciaPort {

    private final IdempotenciaJpaRepository repository;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio Spring Data
     */
    public IdempotenciaPersistenceAdapter(IdempotenciaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<RegistroIdempotencia> buscar(String sujeto, UUID clave) {
        return repository
                .findById(new IdempotenciaEntity.Clave(sujeto, clave))
                .map(e -> new RegistroIdempotencia(
                        e.getSujeto(),
                        e.getClave(),
                        e.getHuella(),
                        new MovimientoId(e.getMovimientoId()),
                        e.getCreadoEn()));
    }

    @Override
    public void guardar(RegistroIdempotencia registro) {
        repository.save(new IdempotenciaEntity(
                registro.sujeto(),
                registro.clave(),
                registro.huella(),
                registro.movimientoId().valor(),
                registro.creadoEn()));
    }
}
