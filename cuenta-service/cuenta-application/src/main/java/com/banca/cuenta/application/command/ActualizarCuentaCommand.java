package com.banca.cuenta.application.command;

import com.banca.cuenta.domain.model.TipoCuenta;

/**
 * Cambios de una cuenta. Los valores nulos se conservan.
 *
 * @param tipo tipo nuevo
 * @param estado estado nuevo
 */
public record ActualizarCuentaCommand(TipoCuenta tipo, Boolean estado) {}
