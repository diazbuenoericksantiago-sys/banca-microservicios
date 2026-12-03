package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.command.RegistrarMovimientoCommand;
import com.banca.cuenta.application.model.MovimientoRegistrado;
import java.util.UUID;

/** Registra movimientos de forma idempotente (F2/F3). */
public interface RegistrarMovimientoUseCase {

    /**
     * Registra el movimiento. Un reintento con la misma clave y el mismo contenido devuelve el movimiento original
     * sin aplicarlo de nuevo.
     *
     * @param comando movimiento
     * @param claveIdempotencia valor de {@code Idempotency-Key}
     * @return movimiento registrado
     */
    MovimientoRegistrado registrar(RegistrarMovimientoCommand comando, UUID claveIdempotencia);
}
