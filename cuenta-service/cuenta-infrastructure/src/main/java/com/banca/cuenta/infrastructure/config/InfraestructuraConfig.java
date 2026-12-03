package com.banca.cuenta.infrastructure.config;

import com.banca.cuenta.infrastructure.adapter.in.messaging.EventoInvalidoException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.util.backoff.ExponentialBackOff;

/** Manejo de errores del consumidor: reintentos con backoff exponencial y Dead Letter Topic. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CuentaInfraProperties.class)
public class InfraestructuraConfig {

    /** Sufijo de la Dead Letter Topic. */
    public static final String SUFIJO_DLT = ".DLT";

    /**
     * Errores transitorios: reintentos con backoff exponencial; agotados, el registro va a la DLT con las cabeceras
     * de la excepcion. Errores permanentes (evento mal formado): directo a la DLT.
     *
     * @param kafka productor para la DLT
     * @param properties propiedades del servicio
     * @return manejador de errores que Spring Boot asocia al contenedor de listeners
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, String> kafka, CuentaInfraProperties properties) {
        DeadLetterPublishingRecoverer dlt = new DeadLetterPublishingRecoverer(
                kafka, (registro, error) -> new TopicPartition(registro.topic() + SUFIJO_DLT, registro.partition()));
        CuentaInfraProperties.Eventos eventos = properties.eventos();
        ExponentialBackOff backoff =
                new ExponentialBackOff(eventos.backoffInicial().toMillis(), 2.0);
        backoff.setMaxAttempts(eventos.reintentos());
        DefaultErrorHandler manejador = new DefaultErrorHandler(dlt, backoff);
        manejador.addNotRetryableExceptions(EventoInvalidoException.class, DeserializationException.class);
        return manejador;
    }

    /**
     * Dead Letter Topic de los eventos de clientes (mismas particiones que el origen).
     *
     * @param properties propiedades del servicio
     * @return definicion del topico
     */
    @Bean
    public NewTopic topicoClientesDlt(CuentaInfraProperties properties) {
        CuentaInfraProperties.Eventos eventos = properties.eventos();
        return TopicBuilder.name(eventos.topicoClientes() + SUFIJO_DLT)
                .partitions(eventos.particiones())
                .replicas(eventos.replicas())
                .build();
    }
}
