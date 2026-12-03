package com.banca.platform.config;

import com.banca.platform.error.GlobalExceptionHandler;
import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.web.CorrelationIdFilter;
import com.banca.platform.web.RequestSizeLimitFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Componentes web transversales: errores RFC 9457, correlacion y limite de tamano de peticion. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(ChassisProperties.class)
public class ChassisWebAutoConfiguration {

    /**
     * Escritor de errores para filtros y seguridad.
     *
     * @param jsonMapper mapper JSON de la aplicacion
     * @return escritor de {@code ProblemDetail}
     */
    @Bean
    @ConditionalOnMissingBean
    public ProblemDetailWriter problemDetailWriter(JsonMapper jsonMapper) {
        return new ProblemDetailWriter(jsonMapper);
    }

    /**
     * Deserializacion estricta: un campo desconocido o un primitivo nulo produce 400. Evita la asignacion
     * masiva (por ejemplo, enviar {@code "rol": "ADMIN"} o {@code "saldo": 1000000}) y errores silenciosos.
     *
     * @return personalizador del {@link JsonMapper} de Spring Boot
     */
    @Bean
    public JsonMapperBuilderCustomizer chassisDeserializacionEstricta() {
        return builder -> builder.enable(
                DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    /**
     * Manejador global de errores tecnicos (menor precedencia que los de cada servicio).
     *
     * @return manejador global
     */
    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler chassisGlobalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    /**
     * Filtro de correlacion de peticiones.
     *
     * @return filtro
     */
    @Bean
    @ConditionalOnMissingBean
    public CorrelationIdFilter correlationIdFilter() {
        return new CorrelationIdFilter();
    }

    /**
     * Filtro de tamano maximo de peticion.
     *
     * @param properties propiedades del chassis
     * @param writer escritor de errores
     * @return filtro
     */
    @Bean
    @ConditionalOnMissingBean
    public RequestSizeLimitFilter requestSizeLimitFilter(ChassisProperties properties, ProblemDetailWriter writer) {
        return new RequestSizeLimitFilter(properties.web().maxBodyBytes(), writer);
    }
}
