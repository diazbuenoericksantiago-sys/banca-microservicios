package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.domain.model.MovimientoId;

/** Actualiza los metadatos de un movimiento (nunca sus datos financieros). */
public interface ActualizarMovimientoUseCase {

    /**
     * Cambia la descripcion.
     *
     * @param movimientoId identificador
     * @param descripcion descripcion nueva
     * @return movimiento actualizado
     */
    MovimientoResultado actualizarDescripcion(MovimientoId movimientoId, String descripcion);
}
