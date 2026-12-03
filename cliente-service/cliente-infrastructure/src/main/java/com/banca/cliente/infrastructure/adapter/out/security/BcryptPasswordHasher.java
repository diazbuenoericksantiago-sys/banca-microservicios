package com.banca.cliente.infrastructure.adapter.out.security;

import com.banca.cliente.domain.port.PasswordHasher;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Hash de contrasenas con BCrypt mediante {@code DelegatingPasswordEncoder}.
 *
 * <p>El prefijo {@code {bcrypt}} de cada hash permite migrar a otro algoritmo (por ejemplo Argon2) sin invalidar
 * las contrasenas existentes.
 */
@Component
public class BcryptPasswordHasher implements PasswordHasher {

    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Override
    public String hash(String contrasena) {
        return encoder.encode(contrasena);
    }

    @Override
    public boolean coincide(String contrasena, String hash) {
        return encoder.matches(contrasena, hash);
    }
}
