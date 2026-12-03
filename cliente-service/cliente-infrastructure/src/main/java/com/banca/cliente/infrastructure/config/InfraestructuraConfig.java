package com.banca.cliente.infrastructure.config;

import com.banca.cliente.infrastructure.adapter.out.messaging.OutboxJpaRepository;
import com.banca.cliente.infrastructure.adapter.out.messaging.OutboxRelay;
import com.banca.cliente.infrastructure.adapter.out.security.JwtTokenIssuer;
import com.banca.platform.config.ChassisProperties;
import com.banca.platform.security.RsaKeys;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Clock;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Ensamblaje de los adaptadores que necesitan configuracion explicita. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ClienteInfraProperties.class)
public class InfraestructuraConfig {

    /**
     * Emisor de JWT con la llave privada montada como secreto y la publica del chassis.
     *
     * @param properties propiedades del servicio
     * @param chassis propiedades del chassis (llave publica, emisor y audiencia)
     * @param clock reloj
     * @return emisor
     */
    @Bean
    public JwtTokenIssuer jwtTokenIssuer(ClienteInfraProperties properties, ChassisProperties chassis, Clock clock) {
        ChassisProperties.Security seguridad = chassis.security();
        return new JwtTokenIssuer(
                RsaKeys.publicKey(seguridad.jwtPublicKey()),
                RsaKeys.privateKey(properties.jwt().privateKey()),
                new JwtTokenIssuer.Configuracion(
                        seguridad.issuer(),
                        seguridad.audience(),
                        properties.jwt().vigencia(),
                        properties.jwt().keyId()),
                clock);
    }

    /**
     * Relay del outbox protegido por circuit breaker.
     *
     * @param outbox repositorio del outbox
     * @param kafka productor
     * @param transactionManager transacciones
     * @param circuitBreakers registro de Resilience4j
     * @param properties propiedades del servicio
     * @param clock reloj
     * @return relay
     */
    @Bean
    public OutboxRelay outboxRelay(
            OutboxJpaRepository outbox,
            KafkaTemplate<String, String> kafka,
            PlatformTransactionManager transactionManager,
            CircuitBreakerRegistry circuitBreakers,
            ClienteInfraProperties properties,
            Clock clock) {
        ClienteInfraProperties.Outbox config = properties.outbox();
        return new OutboxRelay(
                outbox,
                kafka,
                new TransactionTemplate(transactionManager),
                circuitBreakers.circuitBreaker("kafka-outbox"),
                new OutboxRelay.Configuracion(config.topico(), config.lote(), config.timeout(), config.retencion()),
                clock);
    }

    /**
     * Topico de eventos de clientes (se crea si no existe).
     *
     * @param properties propiedades del servicio
     * @return definicion del topico
     */
    @Bean
    public NewTopic topicoClientes(ClienteInfraProperties properties) {
        ClienteInfraProperties.Outbox config = properties.outbox();
        return TopicBuilder.name(config.topico())
                .partitions(config.particiones())
                .replicas(config.replicas())
                .config("min.insync.replicas", config.replicas() > 1 ? "2" : "1")
                .build();
    }
}
