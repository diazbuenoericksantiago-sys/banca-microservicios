package com.banca.cuenta.application.command;

import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;

/**
 * Datos para abrir una cuenta.
 *
 * @param numero numero de cuenta
 * @param tipo tipo de cuenta
 * @param saldoInicial saldo de apertura
 * @param estado estado inicial
 * @param clienteId titular
 */
public record AbrirCuentaCommand(
        NumeroCuenta numero, TipoCuenta tipo, Dinero saldoInicial, boolean estado, ClienteId clienteId) {}
