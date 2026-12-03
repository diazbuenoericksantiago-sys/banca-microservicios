package com.banca.cuenta.infrastructure.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades de cuenta-service ({@code banca.cuenta.*}).
 *
 * @param eventos consumo de eventos de clientes
 * @param datasource pools de conexiones
 * @param reportes parametros del reporte
 */
@ConfigurationProperties(prefix = "banca.cuenta")
public record CuentaInfraProperties(
        @DefaultValue Eventos eventos,
        @DefaultValue Datasource datasource,
        @DefaultValue Reportes reportes) {

    /**
     * Consumo de eventos.
     *
     * @param topicoClientes topico de eventos de clientes
     * @param reintentos reintentos ante errores transitorios antes de enviar a la DLT
     * @param backoffInicial espera antes del primer reintento
     * @param particiones particiones del topico DLT
     * @param replicas replicas del topico DLT
     */
    public record Eventos(
            @DefaultValue("clientes.v1.eventos") String topicoClientes,
            @DefaultValue("3") int reintentos,
            @DefaultValue("PT0.5S") Duration backoffInicial,
            @DefaultValue("3") int particiones,
            @DefaultValue("1") short replicas) {}

    /**
     * Pools de conexiones.
     *
     * @param lecturaUrl URL JDBC de la replica de lectura; si se omite, se usa la del escritor
     */
    public record Datasource(String lecturaUrl) {}

    /**
     * Reporte de estado de cuenta.
     *
     * @param zona zona horaria en que se interpretan los dias del periodo
     */
    public record Reportes(
            @DefaultValue("America/Guayaquil") ZoneId zona) {}
}
