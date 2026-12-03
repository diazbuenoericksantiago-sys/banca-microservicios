package com.banca.cuenta.infrastructure.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

/**
 * Dos pools HikariCP: escritor (primario) y lector (replica). Las transacciones de solo lectura (consultas y
 * reportes) usan el lector; el resto, el escritor. En local ambos apuntan a la misma base; en AWS el lector apunta
 * al endpoint de lectura de Aurora.
 *
 * <p>{@link LazyConnectionDataSourceProxy} decide el pool al primer uso real de la conexion, cuando ya se sabe si la
 * transaccion es de solo lectura.
 */
@Configuration(proxyBeanMethods = false)
public class DataSourceConfig {

    /**
     * Pool de escritura, configurado con {@code spring.datasource.hikari.*}.
     *
     * @param detalles conexion provista por Testcontainers u otro origen, si existe
     * @param properties propiedades {@code spring.datasource.*}
     * @return pool de escritura
     */
    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource escrituraDataSource(
            ObjectProvider<JdbcConnectionDetails> detalles, DataSourceProperties properties) {
        return crear(detalles, properties, null);
    }

    /**
     * Pool de lectura, configurado con {@code banca.cuenta.datasource.lectura.hikari.*}.
     *
     * @param detalles conexion provista por Testcontainers u otro origen, si existe
     * @param properties propiedades {@code spring.datasource.*}
     * @param cuenta propiedades del servicio
     * @return pool de lectura
     */
    @Bean
    @ConfigurationProperties("banca.cuenta.datasource.lectura.hikari")
    public HikariDataSource lecturaDataSource(
            ObjectProvider<JdbcConnectionDetails> detalles,
            DataSourceProperties properties,
            CuentaInfraProperties cuenta) {
        HikariDataSource pool = crear(detalles, properties, cuenta.datasource().lecturaUrl());
        pool.setReadOnly(true);
        return pool;
    }

    /**
     * DataSource que enruta segun la transaccion.
     *
     * @param escritura pool de escritura
     * @param lectura pool de lectura
     * @return proxy de enrutamiento
     */
    @Bean
    @Primary
    public DataSource dataSource(
            @Qualifier("escrituraDataSource") DataSource escritura,
            @Qualifier("lecturaDataSource") DataSource lectura) {
        LazyConnectionDataSourceProxy proxy = new LazyConnectionDataSourceProxy(escritura);
        proxy.setReadOnlyDataSource(lectura);
        return proxy;
    }

    private static HikariDataSource crear(
            ObjectProvider<JdbcConnectionDetails> detalles, DataSourceProperties properties, String urlLectura) {
        JdbcConnectionDetails conexion = detalles.getIfAvailable();
        HikariDataSource pool = new HikariDataSource();
        if (conexion != null) {
            pool.setJdbcUrl(conexion.getJdbcUrl());
            pool.setUsername(conexion.getUsername());
            pool.setPassword(conexion.getPassword());
        } else {
            pool.setJdbcUrl(properties.determineUrl());
            pool.setUsername(properties.determineUsername());
            pool.setPassword(properties.determinePassword());
        }
        if (urlLectura != null && !urlLectura.isBlank()) {
            pool.setJdbcUrl(urlLectura);
        }
        return pool;
    }
}
