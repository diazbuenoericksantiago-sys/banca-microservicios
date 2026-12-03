package com.banca.cuenta.it;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Emite JWT como lo haria cliente-service, con llaves RSA efimeras generadas en {@code target/}. Publica para
 * que Karate pueda invocarla.
 */
public final class Tokens {

    private static final Path DIRECTORIO = Path.of("target", "llaves-it");
    private static final KeyPair LLAVES = generar();
    private static final String PUBLICA =
            escribir("jwt-publica.pem", LLAVES.getPublic().getEncoded());

    private Tokens() {}

    /**
     * Ubicacion de la llave publica para {@code banca.chassis.security.jwt-public-key}.
     *
     * @return URI {@code file:}
     */
    public static String llavePublica() {
        return PUBLICA;
    }

    /**
     * Token de un operador administrador.
     *
     * @return JWT firmado
     */
    public static String admin() {
        return firmar("operador-" + UUID.randomUUID(), "ADMIN");
    }

    /**
     * Token de un cliente.
     *
     * @param clienteId identificador del cliente (claim {@code sub})
     * @return JWT firmado
     */
    public static String cliente(String clienteId) {
        return firmar(clienteId, "CLIENTE");
    }

    private static String firmar(String sujeto, String rol) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(sujeto)
                .issuer("banca-cliente-service")
                .audience("banca-api")
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(600)))
                .claim("roles", List.of(rol))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner(LLAVES.getPrivate()));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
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

    private static String escribir(String nombre, byte[] der) {
        String pem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                        .encodeToString(der)
                + "\n-----END PUBLIC KEY-----\n";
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
