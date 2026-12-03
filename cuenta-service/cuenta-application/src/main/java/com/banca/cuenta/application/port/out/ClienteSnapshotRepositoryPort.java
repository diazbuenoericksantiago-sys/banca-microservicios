package com.banca.cuenta.application.port.out;

import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import java.util.Optional;

/** Replica local de clientes. */
public interface ClienteSnapshotRepositoryPort {

    /**
     * Busca la replica de un cliente.
     *
     * @param clienteId cliente
     * @return replica, si ya se sincronizo
     */
    Optional<ClienteSnapshot> buscar(ClienteId clienteId);

    /**
     * Crea o reemplaza la replica.
     *
     * @param snapshot datos del cliente
     */
    void guardar(ClienteSnapshot snapshot);
}
