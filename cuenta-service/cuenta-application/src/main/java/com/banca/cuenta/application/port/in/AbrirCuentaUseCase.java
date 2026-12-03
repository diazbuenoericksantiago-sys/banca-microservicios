package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.command.AbrirCuentaCommand;
import com.banca.cuenta.application.model.CuentaResultado;

/** Abre una cuenta para un cliente activo. */
public interface AbrirCuentaUseCase {

    /**
     * Abre la cuenta.
     *
     * @param comando datos de la cuenta
     * @return cuenta creada
     */
    CuentaResultado abrir(AbrirCuentaCommand comando);
}
