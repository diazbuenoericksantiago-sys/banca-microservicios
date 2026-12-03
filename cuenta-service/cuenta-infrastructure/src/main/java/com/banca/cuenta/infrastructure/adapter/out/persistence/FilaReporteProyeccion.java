package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.domain.model.TipoCuenta;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Proyeccion de la consulta del estado de cuenta (una fila por cuenta y movimiento del periodo).
 *
 * @param numeroCuenta numero de cuenta
 * @param tipo tipo de cuenta
 * @param saldoInicial saldo de apertura
 * @param saldoDisponible saldo actual
 * @param estado estado de la cuenta
 * @param movimientoId movimiento, o {@code null} si la cuenta no tuvo movimientos en el periodo
 * @param fecha fecha del movimiento
 * @param valor valor del movimiento
 * @param saldo saldo resultante
 * @param descripcion descripcion
 */
public record FilaReporteProyeccion(
        String numeroCuenta,
        TipoCuenta tipo,
        BigDecimal saldoInicial,
        BigDecimal saldoDisponible,
        boolean estado,
        UUID movimientoId,
        Instant fecha,
        BigDecimal valor,
        BigDecimal saldo,
        String descripcion) {}
