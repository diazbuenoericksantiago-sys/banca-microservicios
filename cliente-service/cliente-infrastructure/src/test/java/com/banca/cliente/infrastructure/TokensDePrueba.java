package com.banca.cliente.infrastructure;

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

/** Llaves efimeras y tokens firmados para pruebas. Nada de esto se versiona. */
public final class TokensDePrueba {

    /** Par de llaves de firma generado al cargar la clase. */
    public static final KeyPair LLAVES = generar();

    private static final Path DIRECTORIO = crearDirectorio();
    private static final String PUBLICA =
            escribir("publica.pem", "PUBLIC KEY", LLAVES.getPublic().getEncoded());
    private static final String PRIVADA =
            escribir("privada.pem", "PRIVATE KEY", LLAVES.getPrivate().getEncoded());

    private TokensDePrueba() {}

    /**
     * Ubicacion de la llave publica en formato de recurso de Spring.
     *
     * @return URI {@code file:}
     */
    public static String uriLlavePublica() {
        return PUBLICA;
    }

    /**
     * Ubicacion de la llave privada en formato de recurso de Spring.
     *
     * @return URI {@code file:}
     */
    public static String uriLlavePrivada() {
        return PRIVADA;
    }

    /**
     * Token valido.
     *
     * @param sujeto claim {@code sub}
     * @param rol rol del usuario
     * @return JWT firmado
     */
    public static String token(String sujeto, String rol) {
        return firmar(sujeto, rol, Instant.now().plusSeconds(300), LLAVES);
    }

    /**
     * Token de administrador.
     *
     * @return JWT firmado con rol ADMIN
     */
    public static String admin() {
        return token(UUID.randomUUID().toString(), "ADMIN");
    }

    /**
     * Token expirado.
     *
     * @return JWT vencido hace una hora
     */
    public static String expirado() {
        return firmar(UUID.randomUUID().toString(), "ADMIN", Instant.now().minusSeconds(3600), LLAVES);
    }

    /**
     * Token firmado con una llave ajena.
     *
     * @return JWT falsificado
     */
    public static String falsificado() {
        return firmar(UUID.randomUUID().toString(), "ADMIN", Instant.now().plusSeconds(300), generar());
    }

    private static String firmar(String sujeto, String rol, Instant expira, KeyPair llaves) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(sujeto)
                .issuer("banca-cliente-service")
                .audience("banca-api")
                .issueTime(new Date())
                .expirationTime(Date.from(expira))
                .claim("roles", List.of(rol))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner(llaves.getPrivate()));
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

    private static Path crearDirectorio() {
        try {
            Path directorio = Path.of("target", "llaves-prueba");
            Files.createDirectories(directorio);
            return directorio;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String escribir(String nombre, String tipo, byte[] der) {
        String cuerpo = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der);
        String pem = "-----BEGIN " + tipo + "-----\n" + cuerpo + "\n-----END " + tipo + "-----\n";
        try {
            Path archivo = DIRECTORIO.resolve(nombre);
            Files.writeString(archivo, pem, StandardCharsets.US_ASCII);
            return archivo.toAbsolutePath().toUri().toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
