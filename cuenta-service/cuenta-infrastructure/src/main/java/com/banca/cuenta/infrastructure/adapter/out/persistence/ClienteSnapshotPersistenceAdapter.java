package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.application.port.out.ClienteSnapshotRepositoryPort;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Adaptador de la replica local de clientes. */
@Component
public class ClienteSnapshotPersistenceAdapter implements ClienteSnapshotRepositoryPort {

    private final ClienteSnapshotJpaRepository repository;
    private final Clock clock;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio Spring Data
     * @param clock reloj del sistema
     */
    public ClienteSnapshotPersistenceAdapter(ClienteSnapshotJpaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public Optional<ClienteSnapshot> buscar(ClienteId clienteId) {
        return repository
                .findById(clienteId.valor())
                .map(e -> new ClienteSnapshot(
                        clienteId, e.getNombre(), e.isEstado(), e.isEliminado(), e.getVersionCliente()));
    }

    @Override
    public void guardar(ClienteSnapshot snapshot) {
        ClienteSnapshotEntity entity = repository
                .findById(snapshot.clienteId().valor())
                .orElseGet(() -> new ClienteSnapshotEntity(snapshot.clienteId().valor()));
        entity.actualizar(
                snapshot.nombre(), snapshot.estado(), snapshot.eliminado(), snapshot.version(), clock.instant());
        repository.save(entity);
    }
}
