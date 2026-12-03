package com.banca.cuenta.infrastructure.config;

import com.banca.cuenta.infrastructure.adapter.in.rest.CuentaRestMapper;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Componentes de la API REST que dependen de la configuracion del servicio. */
@Configuration(proxyBeanMethods = false)
public class RestConfig {

    /**
     * Zona horaria del banco: define que instantes pertenecen a cada dia en filtros y reportes.
     *
     * @param properties propiedades del servicio
     * @return zona horaria
     */
    @Bean
    public ZoneId zonaBanco(CuentaInfraProperties properties) {
        return properties.reportes().zona();
    }

    /**
     * Traductor de DTO.
     *
     * @param zonaBanco zona horaria del banco
     * @return traductor
     */
    @Bean
    public CuentaRestMapper cuentaRestMapper(ZoneId zonaBanco) {
        return new CuentaRestMapper(zonaBanco);
    }
}
