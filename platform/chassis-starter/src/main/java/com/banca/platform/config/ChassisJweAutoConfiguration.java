package com.banca.platform.config;

import com.banca.platform.crypto.JweFilter;
import com.banca.platform.crypto.JweService;
import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.security.RsaKeys;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** Cifrado opcional de payloads con JWE. Se activa con {@code banca.chassis.jwe.enabled=true}. */
@AutoConfiguration(after = ChassisWebAutoConfiguration.class)
@ConditionalOnProperty(prefix = "banca.chassis.jwe", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(ChassisProperties.class)
public class ChassisJweAutoConfiguration {

    /**
     * Servicio de cifrado JWE con el par de llaves del canal.
     *
     * @param properties propiedades del chassis
     * @return servicio de cifrado
     */
    @Bean
    public JweService jweService(ChassisProperties properties) {
        ChassisProperties.Jwe jwe = properties.jwe();
        return new JweService(RsaKeys.privateKey(jwe.privateKey()), RsaKeys.publicKey(jwe.publicKey()), jwe.keyId());
    }

    /**
     * Filtro que descifra peticiones y cifra respuestas.
     *
     * @param jweService servicio de cifrado
     * @param writer escritor de errores
     * @return filtro
     */
    @Bean
    public JweFilter jweFilter(JweService jweService, ProblemDetailWriter writer) {
        return new JweFilter(jweService, writer);
    }
}
