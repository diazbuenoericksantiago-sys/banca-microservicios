package com.banca.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.platform.TestKeys;
import java.io.UncheckedIOException;
import java.security.KeyPair;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;

class RsaKeysTest {

    @Test
    void leeLlavesPemPublicaYPrivada() {
        KeyPair keys = TestKeys.rsa(2048);

        assertThat(RsaKeys.publicKey(TestKeys.publicPem(keys))).isEqualTo(keys.getPublic());
        assertThat(RsaKeys.privateKey(TestKeys.privatePem(keys)).getModulus())
                .isEqualTo(((java.security.interfaces.RSAPrivateKey) keys.getPrivate()).getModulus());
    }

    @Test
    void fallaDeFormaControladaSiElArchivoNoExiste() {
        FileSystemResource inexistente = new FileSystemResource("no-existe/llave.pem");

        assertThatThrownBy(() -> RsaKeys.publicKey(inexistente)).isInstanceOf(UncheckedIOException.class);
        assertThatThrownBy(() -> RsaKeys.privateKey(inexistente)).isInstanceOf(UncheckedIOException.class);
    }
}
