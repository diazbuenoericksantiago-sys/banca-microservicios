package com.banca.platform.config;

import com.banca.platform.error.ProblemDetailWriter;
import com.banca.platform.security.JwtSupport;
import com.banca.platform.security.ProblemDetailSecurityHandlers;
import com.banca.platform.security.RsaKeys;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

/**
 * Defaults de resource server: validacion de JWT con llave publica montada como secreto (sin llamadas
 * sincronas a otros servicios), API sin estado y respuestas 401/403 con formato RFC 9457.
 *
 * <p>Se registra antes que las configuraciones por defecto de Spring Boot para que su cadena de filtros sea la
 * unica activa. Un servicio puede reemplazarla declarando su propio {@link SecurityFilterChain}.
 */
@AutoConfiguration(
        after = ChassisWebAutoConfiguration.class,
        beforeName = {
            "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
            "org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration",
            "org.springframework.boot.security.oauth2.server.resource.autoconfigure.web"
                    + ".OAuth2ResourceServerWebSecurityAutoConfiguration"
        })
@ConditionalOnClass(JwtDecoder.class)
@EnableConfigurationProperties(ChassisProperties.class)
public class ChassisSecurityAutoConfiguration {

    /**
     * Rutas tecnicas publicas comunes a todos los servicios. La documentacion OpenAPI se publica bajo
     * {@code /docs/<servicio>/} para que el gateway (Nginx o ALB) la enrute sin reescribir rutas.
     */
    static final List<String> RUTAS_TECNICAS = List.of(
            "/actuator/health/**",
            "/actuator/info",
            "/actuator/prometheus",
            "/docs/*/v3/api-docs/**",
            "/docs/*/v3/api-docs.yaml",
            "/docs/*/swagger-ui/**",
            "/docs/*/swagger-ui.html");

    /**
     * Decodificador de JWT RS256.
     *
     * @param properties propiedades del chassis
     * @return decodificador con validaciones de emisor y audiencia
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "banca.chassis.security", name = "jwt-public-key")
    public JwtDecoder jwtDecoder(ChassisProperties properties) {
        ChassisProperties.Security security = properties.security();
        return JwtSupport.decoder(RsaKeys.publicKey(security.jwtPublicKey()), security.issuer(), security.audience());
    }

    /**
     * Convertidor de roles del token a autoridades de Spring Security.
     *
     * @return convertidor
     */
    @Bean
    @ConditionalOnMissingBean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        return JwtSupport.authenticationConverter();
    }

    /**
     * Manejadores 401/403.
     *
     * @param writer escritor de errores
     * @return manejadores
     */
    @Bean
    @ConditionalOnMissingBean
    public ProblemDetailSecurityHandlers problemDetailSecurityHandlers(ProblemDetailWriter writer) {
        return new ProblemDetailSecurityHandlers(writer);
    }

    /** Cadena de filtros HTTP del resource server. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnProperty(prefix = "banca.chassis.security", name = "jwt-public-key")
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    @EnableWebSecurity
    @EnableMethodSecurity
    static class FilterChainConfiguration {

        /**
         * API sin estado protegida con tokens bearer.
         *
         * <p>CSRF se desactiva porque la API no usa cookies ni sesiones: la credencial viaja en el encabezado
         * {@code Authorization}, que un sitio de terceros no puede adjuntar por su cuenta.
         *
         * @param http configurador de Spring Security
         * @param properties propiedades del chassis
         * @param converter convertidor de roles
         * @param handlers respuestas 401/403
         * @return cadena de filtros
         * @throws Exception si la configuracion es invalida
         */
        // S4502 revisado: sin cookies ni sesion no hay credencial ambiental que un sitio ajeno pueda reutilizar.
        // Excepcion documentada en docs/seguridad.md.
        @SuppressWarnings("java:S4502")
        @Bean
        SecurityFilterChain bancaSecurityFilterChain(
                HttpSecurity http,
                ChassisProperties properties,
                JwtAuthenticationConverter converter,
                ProblemDetailSecurityHandlers handlers)
                throws Exception {
            List<String> publicas = new ArrayList<>(RUTAS_TECNICAS);
            publicas.addAll(properties.security().rutasPublicas());
            http.csrf(csrf -> csrf.disable())
                    .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(rutas -> rutas.requestMatchers(publicas.toArray(String[]::new))
                            .permitAll()
                            .anyRequest()
                            .authenticated())
                    .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(converter))
                            .authenticationEntryPoint(handlers)
                            .accessDeniedHandler(handlers))
                    .exceptionHandling(errores ->
                            errores.authenticationEntryPoint(handlers).accessDeniedHandler(handlers))
                    .headers(cabeceras -> cabeceras
                            .frameOptions(frame -> frame.deny())
                            .referrerPolicy(
                                    referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                            .contentSecurityPolicy(csp -> csp.policyDirectives(
                                    "default-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'none'")));
            return http.build();
        }
    }
}
