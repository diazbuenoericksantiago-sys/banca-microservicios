package com.banca.cliente.infrastructure.adapter.out.security;

import com.banca.cliente.application.port.out.UsuarioActualPort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Usuario autenticado tomado del contexto de Spring Security (token JWT validado). */
@Component
public class SpringUsuarioActual implements UsuarioActualPort {

    private static final String ROL_ADMIN = "ROLE_ADMIN";

    @Override
    public String sujeto() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion == null ? "" : autenticacion.getName();
    }

    @Override
    public boolean esAdmin() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion != null
                && autenticacion.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(ROL_ADMIN::equals);
    }
}
