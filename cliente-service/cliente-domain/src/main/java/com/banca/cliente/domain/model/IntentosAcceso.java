package com.banca.cliente.domain.model;

import java.time.Duration;
import java.time.Instant;

/**
 * Control de intentos fallidos de autenticacion (mitigacion de fuerza bruta).
 *
 * <p>Al llegar a {@value #MAX_FALLIDOS} fallos consecutivos el acceso se bloquea durante
 * {@link #DURACION_BLOQUEO}. Un ingreso exitoso reinicia el contador.
 *
 * @param fallidos fallos consecutivos desde el ultimo ingreso exitoso o bloqueo
 * @param bloqueadoHasta instante hasta el que el acceso esta bloqueado, o {@code null}
 */
public record IntentosAcceso(int fallidos, Instant bloqueadoHasta) {

    /** Fallos consecutivos que provocan el bloqueo. */
    public static final int MAX_FALLIDOS = 5;
    /** Duracion del bloqueo. */
    public static final Duration DURACION_BLOQUEO = Duration.ofMinutes(15);

    /** Valida el contador. */
    public IntentosAcceso {
        if (fallidos < 0) {
            throw new IllegalArgumentException("fallidos no puede ser negativo");
        }
    }

    /**
     * Estado inicial, sin fallos ni bloqueo.
     *
     * @return intentos en cero
     */
    public static IntentosAcceso ninguno() {
        return new IntentosAcceso(0, null);
    }

    /**
     * Indica si el acceso esta bloqueado.
     *
     * @param ahora instante actual
     * @return {@code true} si el bloqueo sigue vigente
     */
    public boolean bloqueado(Instant ahora) {
        return bloqueadoHasta != null && ahora.isBefore(bloqueadoHasta);
    }

    /**
     * Registra un fallo y bloquea el acceso al alcanzar el maximo.
     *
     * @param ahora instante del fallo
     * @return nuevo estado
     */
    public IntentosAcceso registrarFallo(Instant ahora) {
        int total = fallidos + 1;
        if (total >= MAX_FALLIDOS) {
            return new IntentosAcceso(0, ahora.plus(DURACION_BLOQUEO));
        }
        return new IntentosAcceso(total, bloqueadoHasta);
    }
}
