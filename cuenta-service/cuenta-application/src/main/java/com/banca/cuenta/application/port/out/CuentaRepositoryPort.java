package com.banca.cuenta.application.port.out;

import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Instant;
import java.util.Optional;

/** Persistencia de cuentas (patron Repository). */
public interface CuentaRepositoryPort {

    /**
     * Guarda la cuenta (alta o modificacion).
     *
     * @param cuenta agregado
     * @return cuenta guardada, con la version actualizada
     */
    Cuenta guardar(Cuenta cuenta);

    /**
     * Busca una cuenta sin bloquearla.
     *
     * @param numero numero de cuenta
     * @return cuenta, si existe
     */
    Optional<Cuenta> buscar(NumeroCuenta numero);

    /**
     * Busca una cuenta bloqueando su fila hasta el fin de la transaccion ({@code SELECT ... FOR UPDATE}). Serializa
     * los movimientos concurrentes sobre la misma cuenta.
     *
     * @param numero numero de cuenta
     * @return cuenta bloqueada, si existe
     */
    Optional<Cuenta> bloquear(NumeroCuenta numero);

    /**
     * Indica si el numero ya esta registrado.
     *
     * @param numero numero de cuenta
     * @return {@code true} si existe
     */
    boolean existe(NumeroCuenta numero);

    /**
     * Lista cuentas, opcionalmente de un titular.
     *
     * @param titular titular, o {@code null} para todas
     * @param solicitud pagina y orden
     * @return pagina de cuentas
     */
    Pagina<Cuenta> listar(ClienteId titular, SolicitudPagina solicitud);

    /**
     * Inactiva todas las cuentas activas de un cliente.
     *
     * @param titular cliente
     * @param ahora instante del cambio
     * @return cantidad de cuentas inactivadas
     */
    int inactivarDelCliente(ClienteId titular, Instant ahora);
}
