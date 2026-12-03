package com.banca.cuenta.domain.model;

import java.util.Objects;

/**
 * Replica local de lectura de un cliente, alimentada por los eventos de cliente-service. Permite validar al titular
 * y armar reportes sin llamadas sincronas entre servicios. No contiene datos sensibles.
 *
 * @param clienteId identificador del cliente
 * @param nombre nombre para reportes
 * @param estado estado del cliente
 * @param eliminado si fue eliminado (eliminacion logica)
 * @param version version del cliente en su servicio de origen
 */
public record ClienteSnapshot(ClienteId clienteId, String nombre, boolean estado, boolean eliminado, long version) {

    /** Valida los datos obligatorios. */
    public ClienteSnapshot {
        Objects.requireNonNull(clienteId, "clienteId");
        Objects.requireNonNull(nombre, "nombre");
    }

    /**
     * Indica si el cliente puede abrir cuentas.
     *
     * @return {@code true} si esta activo y no eliminado
     */
    public boolean puedeAbrirCuentas() {
        return estado && !eliminado;
    }

    /**
     * Indica si otra version del mismo cliente es mas reciente. Asi un evento atrasado o repetido no pisa datos
     * nuevos (tolerancia a desorden).
     *
     * @param otra version a comparar
     * @return {@code true} si {@code otra} es posterior
     */
    public boolean esAnteriorA(long otra) {
        return version < otra;
    }

    @Override
    public String toString() {
        return "ClienteSnapshot[clienteId=" + clienteId + ", estado=" + estado + ", eliminado=" + eliminado
                + ", version=" + version + "]";
    }
}
