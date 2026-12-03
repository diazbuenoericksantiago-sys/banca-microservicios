package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;

/**
 * Vista de una cuenta para la capa de entrada.
 *
 * @param numero numero de cuenta
 * @param tipo tipo de cuenta
 * @param saldoInicial saldo de apertura
 * @param saldoDisponible saldo actual
 * @param estado estado
 * @param clienteId titular
 * @param version version para ETag
 */
public record CuentaResultado(
        NumeroCuenta numero,
        TipoCuenta tipo,
        Dinero saldoInicial,
        Dinero saldoDisponible,
        boolean estado,
        ClienteId clienteId,
        long version) {

    /**
     * Construye la vista a partir del agregado.
     *
     * @param cuenta agregado
     * @return vista
     */
    public static CuentaResultado de(Cuenta cuenta) {
        return new CuentaResultado(
                cuenta.getNumero(),
                cuenta.getTipo(),
                cuenta.getSaldoInicial(),
                cuenta.getSaldoDisponible(),
                cuenta.isEstado(),
                cuenta.getClienteId(),
                cuenta.getAuditoria().version());
    }
}
