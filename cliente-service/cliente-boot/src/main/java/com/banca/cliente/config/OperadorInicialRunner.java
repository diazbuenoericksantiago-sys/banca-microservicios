package com.banca.cliente.config;

import com.banca.cliente.application.port.in.RegistrarOperadorUseCase;
import com.banca.cliente.infrastructure.config.ClienteInfraProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Crea el operador administrador al arrancar, a partir de {@code BOOTSTRAP_ADMIN_USER} y
 * {@code BOOTSTRAP_ADMIN_PASSWORD} (inyectadas desde un secreto). Es idempotente: si ya existe no lo modifica.
 *
 * <p>Con varias replicas arrancando a la vez, la restriccion UNIQUE de la base decide quien lo crea y las
 * demas continuan normalmente.
 */
@Component
public class OperadorInicialRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(OperadorInicialRunner.class);

    private final RegistrarOperadorUseCase registrarOperador;
    private final ClienteInfraProperties.Admin admin;

    /**
     * Crea el runner.
     *
     * @param registrarOperador caso de uso de registro de operadores
     * @param properties propiedades del servicio
     */
    public OperadorInicialRunner(RegistrarOperadorUseCase registrarOperador, ClienteInfraProperties properties) {
        this.registrarOperador = registrarOperador;
        this.admin = properties.admin();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (admin.usuario() == null || admin.usuario().isBlank() || admin.contrasena() == null) {
            LOG.warn("No se configuro el operador inicial (BOOTSTRAP_ADMIN_USER / BOOTSTRAP_ADMIN_PASSWORD)");
            return;
        }
        try {
            boolean creado = registrarOperador.asegurarOperador(admin.usuario(), admin.contrasena());
            LOG.info(creado ? "Operador inicial creado" : "El operador inicial ya existia");
        } catch (DataIntegrityViolationException e) {
            LOG.info("Otra replica creo el operador inicial al mismo tiempo");
        }
    }
}
