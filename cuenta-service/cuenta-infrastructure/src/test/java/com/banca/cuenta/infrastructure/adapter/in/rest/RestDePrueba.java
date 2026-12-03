package com.banca.cuenta.infrastructure.adapter.in.rest;

import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Beans de la capa REST para las pruebas de slice. */
@TestConfiguration(proxyBeanMethods = false)
class RestDePrueba {

    static final ZoneId GUAYAQUIL = ZoneId.of("America/Guayaquil");

    @Bean
    ZoneId zonaBanco() {
        return GUAYAQUIL;
    }

    @Bean
    CuentaRestMapper cuentaRestMapper(ZoneId zonaBanco) {
        return new CuentaRestMapper(zonaBanco);
    }
}
