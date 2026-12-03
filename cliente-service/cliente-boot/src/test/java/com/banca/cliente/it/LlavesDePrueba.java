package com.banca.cliente.it;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/** Llaves RSA efimeras para firmar los JWT en pruebas. Se generan en {@code target/} y nunca se versionan. */
final class LlavesDePrueba {

    private static final Path DIRECTORIO = Path.of("target", "llaves-it");
    private static final KeyPair LLAVES = generar();
    private static final String PUBLICA =
            escribir("jwt-publica.pem", "PUBLIC KEY", LLAVES.getPublic().getEncoded());
    private static final String PRIVADA =
            escribir("jwt-privada.pem", "PRIVATE KEY", LLAVES.getPrivate().getEncoded());

    private LlavesDePrueba() {}

    static String publica() {
        return PUBLICA;
    }

    static String privada() {
        return PRIVADA;
    }

    private static KeyPair generar() {
        try {
            KeyPairGenerator generador = KeyPairGenerator.getInstance("RSA");
            generador.initialize(2048);
            return generador.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String escribir(String nombre, String tipo, byte[] der) {
        String pem = "-----BEGIN " + tipo + "-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                        .encodeToString(der)
                + "\n-----END " + tipo + "-----\n";
        try {
            Files.createDirectories(DIRECTORIO);
            Path archivo = DIRECTORIO.resolve(nombre);
            Files.writeString(archivo, pem, StandardCharsets.US_ASCII);
            return archivo.toUri().toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
