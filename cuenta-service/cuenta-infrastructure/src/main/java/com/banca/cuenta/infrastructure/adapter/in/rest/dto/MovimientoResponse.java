package com.banca.cuenta.infrastructure.adapter.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Movimiento.
 *
 * @param movimientoId identificador
 * @param numeroCuenta cuenta
 * @param fecha instante del registro (UTC)
 * @param tipo DEPOSITO o RETIRO
 * @param valor valor con signo
 * @param saldo saldo de la cuenta despues del movimiento
 * @param descripcion descripcion
 * @param reversoDe movimiento revertido, si es un reverso
 */
public record MovimientoResponse(
        String movimientoId,
        @Schema(example = "478758") String numeroCuenta,
        Instant fecha,
        @Schema(example = "RETIRO") String tipo,
        @Schema(example = "-575.00") BigDecimal valor,
        @Schema(example = "1425.00") BigDecimal saldo,
        @Schema(example = "Retiro de 575") String descripcion,
        String reversoDe) {}
