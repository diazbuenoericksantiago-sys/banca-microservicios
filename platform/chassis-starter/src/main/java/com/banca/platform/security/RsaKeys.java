package com.banca.platform.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * Carga llaves RSA en formato PEM desde archivos montados como secretos (Docker secrets, Kubernetes Secrets
 * sincronizados desde AWS Secrets Manager). Las llaves nunca se versionan en el repositorio.
 */
public final class RsaKeys {

    private RsaKeys() {}

    /**
     * Lee una llave publica X.509 ({@code -----BEGIN PUBLIC KEY-----}).
     *
     * @param resource ubicacion del archivo PEM
     * @return la llave publica RSA
     */
    public static RSAPublicKey publicKey(Resource resource) {
        try (InputStream in = resource.getInputStream()) {
            return RsaKeyConverters.x509().convert(in);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la llave publica RSA", e);
        }
    }

    /**
     * Lee una llave privada PKCS#8 ({@code -----BEGIN PRIVATE KEY-----}).
     *
     * @param resource ubicacion del archivo PEM
     * @return la llave privada RSA
     */
    public static RSAPrivateKey privateKey(Resource resource) {
        try (InputStream in = resource.getInputStream()) {
            return RsaKeyConverters.pkcs8().convert(in);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la llave privada RSA", e);
        }
    }
}
