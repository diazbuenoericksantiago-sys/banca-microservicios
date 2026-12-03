package com.banca.cuenta.application.command;

import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Solicitud de movimiento.
 *
 * @param numero cuenta
 * @param valor valor con signo (credito positivo, debito negativo)
 * @param descripcion descripcion opcional
 */
public record RegistrarMovimientoCommand(NumeroCuenta numero, Dinero valor, String descripcion) {

    /**
     * Huella SHA-256 del contenido. Permite detectar que una {@code Idempotency-Key} se reutilizo con otra solicitud.
     *
     * @return hash hexadecimal
     */
    public String huella() {
        String contenido = numero.valor() + "|" + valor + "|" + Objects.toString(descripcion, "");
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(contenido.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
