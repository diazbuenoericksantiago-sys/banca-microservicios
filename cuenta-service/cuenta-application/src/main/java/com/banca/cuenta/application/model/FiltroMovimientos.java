package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Instant;

/**
 * Criterios de busqueda de movimientos. Los valores nulos no filtran.
 *
 * @param numeroCuenta cuenta
 * @param clienteId titular de las cuentas
 * @param desde instante inicial (inclusive)
 * @param hasta instante final (exclusivo)
 */
public record FiltroMovimientos(NumeroCuenta numeroCuenta, ClienteId clienteId, Instant desde, Instant hasta) {

    /**
     * Copia del filtro restringida a un titular.
     *
     * @param titular cliente
     * @return filtro restringido
     */
    public FiltroMovimientos delCliente(ClienteId titular) {
        return new FiltroMovimientos(numeroCuenta, titular, desde, hasta);
    }
}
