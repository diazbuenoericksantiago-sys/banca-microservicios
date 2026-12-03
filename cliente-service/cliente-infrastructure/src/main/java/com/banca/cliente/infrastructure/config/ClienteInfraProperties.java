package com.banca.cliente.infrastructure.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;

/**
 * Propiedades del servicio de clientes ({@code banca.cliente.*}).
 *
 * @param jwt emision de tokens
 * @param outbox publicacion de eventos
 * @param contrasena politica de contrasenas de clientes
 * @param admin operador administrador inicial
 */
@ConfigurationProperties(prefix = "banca.cliente")
public record ClienteInfraProperties(
        @DefaultValue Jwt jwt,
        @DefaultValue Outbox outbox,
        @DefaultValue Contrasena contrasena,
        @DefaultValue Admin admin) {

    /**
     * Emision de JWT.
     *
     * @param privateKey llave privada RSA (PEM PKCS#8) montada como secreto
     * @param vigencia duracion de los tokens
     * @param keyId identificador de la llave de firma
     */
    public record Jwt(
            Resource privateKey,
            @DefaultValue("PT15M") Duration vigencia,
            @DefaultValue("banca-jwt-1") String keyId) {}

    /**
     * Outbox transaccional.
     *
     * @param topico topico Kafka de eventos de clientes
     * @param lote eventos por ciclo del relay
     * @param timeout espera maxima por la confirmacion del broker
     * @param retencion tiempo que se conservan los eventos publicados
     * @param particiones particiones del topico
     * @param replicas factor de replicacion del topico
     */
    public record Outbox(
            @DefaultValue("clientes.v1.eventos") String topico,
            @DefaultValue("100") int lote,
            @DefaultValue("PT5S") Duration timeout,
            @DefaultValue("P7D") Duration retencion,
            @DefaultValue("3") int particiones,
            @DefaultValue("1") short replicas) {}

    /**
     * Politica de contrasenas de clientes.
     *
     * @param minimo longitud minima
     */
    public record Contrasena(@DefaultValue("4") int minimo) {}

    /**
     * Operador administrador que se crea al arrancar si no existe.
     *
     * @param usuario usuario
     * @param contrasena contrasena inicial (desde un secreto)
     */
    public record Admin(String usuario, String contrasena) {

        @Override
        public String toString() {
            return "Admin[usuario=" + usuario + ", contrasena=****]";
        }
    }
}
