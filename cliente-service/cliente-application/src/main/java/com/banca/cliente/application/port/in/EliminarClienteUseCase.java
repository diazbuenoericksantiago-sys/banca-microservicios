package com.banca.cliente.application.port.in;

import com.banca.cliente.domain.model.ClienteId;

/** Eliminar (logicamente) un cliente (solo operadores). */
public interface EliminarClienteUseCase {

    /**
     * Elimina el cliente y publica el evento {@code ClienteEliminado}.
     *
     * @param clienteId cliente a eliminar
     * @param versionEsperada version leida por el solicitante ({@code If-Match}), o {@code null}
     */
    void eliminar(ClienteId clienteId, Long versionEsperada);
}
