package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.command.ActualizarCuentaCommand;
import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.domain.model.NumeroCuenta;

/** Actualiza tipo y estado de una cuenta. */
public interface ActualizarCuentaUseCase {

    /**
     * Actualiza la cuenta.
     *
     * @param numero numero de cuenta
     * @param comando cambios
     * @param versionEsperada version de {@code If-Match}, o {@code null}
     * @return cuenta actualizada
     */
    CuentaResultado actualizar(NumeroCuenta numero, ActualizarCuentaCommand comando, Long versionEsperada);
}
