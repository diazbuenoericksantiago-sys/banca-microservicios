package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.domain.model.MovimientoId;

/** Corrige un movimiento con un movimiento compensatorio. */
public interface RevertirMovimientoUseCase {

    /**
     * Registra el reverso. Un movimiento admite un solo reverso.
     *
     * @param movimientoId movimiento a revertir
     * @return movimiento de reverso
     */
    MovimientoResultado revertir(MovimientoId movimientoId);
}
