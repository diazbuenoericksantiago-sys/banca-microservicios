package com.banca.cuenta.infrastructure.adapter.in.messaging;

/** Evento mal formado: reintentarlo no sirve, va directo a la Dead Letter Topic. */
public class EventoInvalidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Crea el error.
     *
     * @param mensaje motivo, sin el contenido del evento
     */
    public EventoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
