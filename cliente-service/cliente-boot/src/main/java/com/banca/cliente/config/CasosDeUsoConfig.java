package com.banca.cliente.config;

import com.banca.cliente.application.port.out.ClienteRepositoryPort;
import com.banca.cliente.application.port.out.EventoPublisherPort;
import com.banca.cliente.application.port.out.OperadorRepositoryPort;
import com.banca.cliente.application.port.out.TokenIssuerPort;
import com.banca.cliente.application.port.out.UnidadDeTrabajoPort;
import com.banca.cliente.application.port.out.UsuarioActualPort;
import com.banca.cliente.application.service.AutenticacionService;
import com.banca.cliente.application.service.ClienteService;
import com.banca.cliente.domain.model.PoliticaContrasena;
import com.banca.cliente.domain.port.PasswordHasher;
import com.banca.cliente.infrastructure.config.ClienteInfraProperties;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Ensambla los casos de uso. La capa de aplicacion no conoce Spring: aqui se registran como beans y se les
 * inyectan los adaptadores que implementan sus puertos.
 */
@Configuration(proxyBeanMethods = false)
public class CasosDeUsoConfig {

    /**
     * Reloj del sistema en UTC; las pruebas lo reemplazan por uno fijo.
     *
     * @return reloj
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Politica de contrasenas de clientes.
     *
     * @param properties propiedades del servicio
     * @return politica
     */
    @Bean
    public PoliticaContrasena politicaContrasena(ClienteInfraProperties properties) {
        return new PoliticaContrasena(properties.contrasena().minimo());
    }

    /**
     * Casos de uso de clientes (crear, consultar, actualizar y eliminar).
     *
     * @param clientes repositorio de clientes
     * @param eventos publicador de eventos (outbox)
     * @param hasher hash de contrasenas
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     * @param politica politica de contrasenas
     * @param clock reloj
     * @return servicio de clientes
     */
    @Bean
    public ClienteService clienteService(
            ClienteRepositoryPort clientes,
            EventoPublisherPort eventos,
            PasswordHasher hasher,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo,
            PoliticaContrasena politica,
            Clock clock) {
        return new ClienteService(
                new ClienteService.Dependencias(clientes, eventos, hasher, usuarioActual, unidadDeTrabajo),
                politica,
                clock);
    }

    /**
     * Casos de uso de autenticacion y registro del operador inicial.
     *
     * @param clientes repositorio de clientes
     * @param operadores repositorio de operadores
     * @param hasher hash de contrasenas
     * @param tokens emisor de tokens
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj
     * @return servicio de autenticacion
     */
    @Bean
    public AutenticacionService autenticacionService(
            ClienteRepositoryPort clientes,
            OperadorRepositoryPort operadores,
            PasswordHasher hasher,
            TokenIssuerPort tokens,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        return new AutenticacionService(clientes, operadores, hasher, tokens, unidadDeTrabajo, clock);
    }
}
