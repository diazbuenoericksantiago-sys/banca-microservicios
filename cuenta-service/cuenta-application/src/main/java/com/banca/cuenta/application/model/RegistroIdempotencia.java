package com.banca.cuenta.application.model;

import com.banca.cuenta.domain.model.MovimientoId;
import java.time.Instant;
import java.util.UUID;

/**
 * Solicitud ya procesada, identificada por usuario y {@code Idempotency-Key}.
 *
 * @param sujeto usuario que envio la solicitud
 * @param clave clave de idempotencia
 * @param huella hash SHA-256 del contenido de la solicitud
 * @param movimientoId movimiento creado por la solicitud original
 * @param creadoEn instante del registro
 */
public record RegistroIdempotencia(
        String sujeto, UUID clave, String huella, MovimientoId movimientoId, Instant creadoEn) {}
