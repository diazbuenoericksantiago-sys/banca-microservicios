package com.banca.cliente.domain.model;

import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Instant;
import java.util.Objects;

/**
 * Contrasena (solo su hash) y control de intentos de un usuario.
 *
 * @param hash hash de la contrasena; nunca la contrasena en claro
 * @param intentos control de intentos fallidos
 */
public record Credencial(String hash, IntentosAcceso intentos) {

    /** Valida que existan ambos datos. */
    public Credencial {
        Objects.requireNonNull(hash, "hash");
        Objects.requireNonNull(intentos, "intentos");
    }

    /**
     * Credencial nueva, sin intentos fallidos.
     *
     * @param hash hash de la contrasena
     * @return credencial
     */
    public static Credencial nueva(String hash) {
        return new Credencial(hash, IntentosAcceso.ninguno());
    }

    /**
     * Verifica una contrasena y actualiza el control de intentos.
     *
     * <p>Mientras el bloqueo esta vigente no se evalua la contrasena, ni siquiera la correcta.
     *
     * @param contrasena contrasena en claro recibida
     * @param hasher algoritmo de hash
     * @param ahora instante actual
     * @return resultado con la credencial actualizada
     */
    public Verificacion verificar(String contrasena, PasswordHasher hasher, Instant ahora) {
        if (intentos.bloqueado(ahora)) {
            return new Verificacion(false, this);
        }
        if (contrasena != null && hasher.coincide(contrasena, hash)) {
            return new Verificacion(true, nueva(hash));
        }
        return new Verificacion(false, new Credencial(hash, intentos.registrarFallo(ahora)));
    }

    @Override
    public String toString() {
        return "Credencial[hash=****, intentos=" + intentos + "]";
    }

    /**
     * Resultado de una verificacion.
     *
     * @param exitosa si la contrasena es correcta y el acceso no esta bloqueado
     * @param credencial credencial con el control de intentos actualizado
     */
    public record Verificacion(boolean exitosa, Credencial credencial) {}
}
