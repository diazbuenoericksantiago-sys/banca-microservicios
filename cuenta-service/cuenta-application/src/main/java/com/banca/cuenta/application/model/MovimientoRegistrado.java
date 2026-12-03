package com.banca.cuenta.application.model;

/**
 * Resultado de registrar un movimiento con {@code Idempotency-Key}.
 *
 * @param movimiento movimiento registrado (o el original, si es un reintento)
 * @param repetido {@code true} si la solicitud ya se habia procesado y no se aplico de nuevo
 */
public record MovimientoRegistrado(MovimientoResultado movimiento, boolean repetido) {}
