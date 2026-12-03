package com.banca.platform.crypto;

import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWEHeader;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSADecrypter;
import com.nimbusds.jose.crypto.RSAEncrypter;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.Map;

/**
 * Cifrado y descifrado de payloads con JWE compacto.
 *
 * <p>Solo se aceptan {@code RSA-OAEP-256} (cifrado de la llave de contenido) y {@code A256GCM} (cifrado
 * autenticado del contenido). Cualquier otra combinacion se rechaza para evitar ataques de degradacion.
 */
public class JweService {

    /** Tamano minimo de llave RSA aceptado para cifrar respuestas. */
    public static final int MIN_RSA_BITS = 2048;

    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;
    private final String keyId;

    /**
     * Crea el servicio.
     *
     * @param privateKey llave privada del servicio para descifrar peticiones
     * @param publicKey llave publica del servicio publicada a los clientes
     * @param keyId identificador de la llave publicada
     */
    public JweService(RSAPrivateKey privateKey, RSAPublicKey publicKey, String keyId) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.keyId = keyId;
    }

    /**
     * Descifra un JWE compacto dirigido al servicio.
     *
     * @param compact JWE en serializacion compacta
     * @return contenido en claro
     * @throws JweException si el JWE es invalido o usa algoritmos no permitidos
     */
    public byte[] descifrar(String compact) {
        try {
            JWEObject jwe = JWEObject.parse(compact.trim());
            JWEHeader header = jwe.getHeader();
            if (!JWEAlgorithm.RSA_OAEP_256.equals(header.getAlgorithm())
                    || !EncryptionMethod.A256GCM.equals(header.getEncryptionMethod())) {
                throw new JweException("Algoritmo JWE no permitido. Use RSA-OAEP-256 con A256GCM");
            }
            jwe.decrypt(new RSADecrypter(privateKey));
            return jwe.getPayload().toBytes();
        } catch (ParseException | JOSEException e) {
            throw new JweException("El payload JWE es invalido o no se pudo descifrar", e);
        }
    }

    /**
     * Cifra un contenido para un destinatario.
     *
     * @param contenido contenido en claro
     * @param destinatario llave publica RSA del destinatario
     * @return JWE en serializacion compacta
     */
    public String cifrar(byte[] contenido, RSAPublicKey destinatario) {
        try {
            JWEObject jwe = new JWEObject(
                    new JWEHeader.Builder(JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A256GCM)
                            .contentType("JSON")
                            .build(),
                    new Payload(contenido));
            jwe.encrypt(new RSAEncrypter(destinatario));
            return jwe.serialize();
        } catch (JOSEException e) {
            throw new JweException("No se pudo cifrar la respuesta", e);
        }
    }

    /**
     * Interpreta la llave publica enviada por el cliente en formato JWK.
     *
     * @param jwkJson JWK RSA publica
     * @return la llave publica
     * @throws JweException si no es una llave publica RSA valida de al menos 2048 bits
     */
    public RSAPublicKey llavePublicaCliente(String jwkJson) {
        if (jwkJson == null || jwkJson.isBlank()) {
            throw new JweException("Debe enviar su llave publica en el encabezado X-Client-Jwk");
        }
        try {
            RSAKey key = RSAKey.parse(jwkJson);
            if (key.isPrivate() || key.size() < MIN_RSA_BITS) {
                throw new JweException("La llave del cliente debe ser publica RSA de al menos 2048 bits");
            }
            return key.toRSAPublicKey();
        } catch (ParseException | JOSEException e) {
            throw new JweException("La llave publica del cliente es invalida", e);
        }
    }

    /**
     * Devuelve la llave publica del servicio en formato JWK para que los clientes cifren sus peticiones.
     *
     * @return JWK publica con uso {@code enc}
     */
    public Map<String, Object> jwkPublica() {
        return new RSAKey.Builder(publicKey)
                .keyUse(KeyUse.ENCRYPTION)
                .algorithm(JWEAlgorithm.RSA_OAEP_256)
                .keyID(keyId)
                .build()
                .toJSONObject();
    }
}
