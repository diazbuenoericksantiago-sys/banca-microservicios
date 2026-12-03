package com.banca.cuenta.application.port.out;

import java.time.Instant;
import java.util.UUID;

/** Registro de eventos ya consumidos (patron Idempotent Consumer). */
public interface EventoProcesadoPort {

    /**
     * Registra el evento si no se habia procesado. Se ejecuta en la misma transaccion que sus efectos.
     *
     * @param eventoId identificador del evento
     * @param ahora instante del procesamiento
     * @return {@code true} si es nuevo; {@code false} si es un duplicado
     */
    boolean registrar(UUID eventoId, Instant ahora);
}
