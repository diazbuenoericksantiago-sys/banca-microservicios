package com.banca.cuenta.application.service;

import com.banca.cuenta.application.port.out.UsuarioActualPort;
import com.banca.cuenta.domain.model.ClienteId;
import java.util.Optional;
import java.util.UUID;

/**
 * Chequeo de propiedad contra IDOR/BOLA (OWASP API1): un administrador accede a todo; un cliente solo a lo suyo. Lo
 * ajeno se trata como inexistente (404) para no confirmar que existe.
 */
final class Autorizacion {

    private final UsuarioActualPort usuarioActual;

    Autorizacion(UsuarioActualPort usuarioActual) {
        this.usuarioActual = usuarioActual;
    }

    boolean esAdmin() {
        return usuarioActual.esAdmin();
    }

    boolean puedeVer(ClienteId titular) {
        return usuarioActual.esAdmin() || titular.toString().equals(usuarioActual.sujeto());
    }

    /** Cliente autenticado; vacio si el sujeto no es un identificador de cliente. */
    Optional<ClienteId> clienteActual() {
        try {
            return Optional.of(new ClienteId(UUID.fromString(usuarioActual.sujeto())));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }

    String sujeto() {
        return usuarioActual.sujeto();
    }
}
