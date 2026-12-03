package com.banca.platform;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

/** Utilidades de llaves RSA efimeras para pruebas (nunca se persisten). */
public final class TestKeys {

    private TestKeys() {}

    /**
     * Genera un par de llaves RSA.
     *
     * @param bits tamano de la llave
     * @return par de llaves
     */
    public static KeyPair rsa(int bits) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Codifica la llave publica como recurso PEM X.509.
     *
     * @param keyPair par de llaves
     * @return recurso PEM
     */
    public static Resource publicPem(KeyPair keyPair) {
        return pem("PUBLIC KEY", keyPair.getPublic().getEncoded());
    }

    /**
     * Codifica la llave privada como recurso PEM PKCS#8.
     *
     * @param keyPair par de llaves
     * @return recurso PEM
     */
    public static Resource privatePem(KeyPair keyPair) {
        return pem("PRIVATE KEY", keyPair.getPrivate().getEncoded());
    }

    private static Resource pem(String type, byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der);
        String pem = "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
        return new ByteArrayResource(pem.getBytes(StandardCharsets.US_ASCII));
    }
}
