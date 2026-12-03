package com.banca.cuenta.application.port.out;

import com.banca.cuenta.application.model.RegistroIdempotencia;
import java.util.Optional;
import java.util.UUID;

/** Solicitudes ya procesadas, por usuario y {@code Idempotency-Key}. */
public interface IdempotenciaPort {

    /**
     * Busca una solicitud procesada.
     *
     * @param sujeto usuario
     * @param clave clave de idempotencia
     * @return registro, si existe
     */
    Optional<RegistroIdempotencia> buscar(String sujeto, UUID clave);

    /**
     * Guarda el registro en la misma transaccion que el movimiento.
     *
     * @param registro registro
     */
    void guardar(RegistroIdempotencia registro);
}
