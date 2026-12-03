package com.banca.cliente.application.port.out;

import com.banca.cliente.domain.event.ClienteEvento;
import java.util.List;

/**
 * Publicacion de eventos de dominio.
 *
 * <p>Debe invocarse dentro de la misma transaccion que guarda el cambio: la implementacion los registra en el
 * outbox transaccional, de modo que el cambio y su evento se confirman o descartan juntos.
 */
public interface EventoPublisherPort {

    /**
     * Registra los eventos para su publicacion.
     *
     * @param eventos eventos en orden de ocurrencia
     */
    void publicar(List<ClienteEvento> eventos);
}
