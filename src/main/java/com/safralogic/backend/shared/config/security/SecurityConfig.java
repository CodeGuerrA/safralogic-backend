package com.safralogic.backend.shared.config.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;

import lombok.RequiredArgsConstructor;

/**
 * Configuracao de seguranca do Spring Security com OAuth2/JWT.
 * Habilita @PreAuthorize para autorizacao baseada em roles.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

        private final RateLimitingFilter rateLimitingFilter;
        private final Environment environment;

        @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
        private String jwkSetUri;

        /** O emissor que o Keycloak grava no token (claim iss): a URL pública do realm, não a interna. */
        @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
        private String issuerUri;

        /** O cliente do backend no Keycloak (a mesma propriedade do login); só token emitido a ele vale. */
        @Value("${keycloak.client-id}")
        private String clientId;

        /** Origens do CORS separadas por vírgula (CORS_ALLOWED_ORIGINS). Vazio = nenhuma origem. */
        @Value("${safralogic.cors.allowed-origins}")
        private String allowedOrigins;

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                http
                                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                                .addFilterBefore(rateLimitingFilter, UsernamePasswordAuthenticationFilter.class)
                                // CSRF desabilitado pois a API é Stateless e usa JWT para autenticação.
                                // Tokens JWT são passados no header Authorization, não via cookies de sessão,
                                // mitigando ataques CSRF tradicionais.
                                .csrf(csrf -> csrf.disable())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth
                                                // "O token atual é válido?" só responde com token: público, dizia sim a todos.
                                                .requestMatchers(HttpMethod.GET, "/api/v1/auth/check").authenticated()
                                                .requestMatchers(publicRoutes()).permitAll()

                                                // Primeiro acesso: ainda não há token; a prova é a senha temporária
                                                // (SEC-03). Criar conta NÃO é público: só DEV, no controller.
                                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/set-password")
                                                .permitAll()
                                                // Troca de e-mail: quem abre o link do e-mail pode estar sem sessão;
                                                // a prova é o token de uso único (OWASP, Changing Registered Email)
                                                .requestMatchers(HttpMethod.POST, "/api/v1/users/email-change/confirm",
                                                                "/api/v1/users/email-change/cancel")
                                                .permitAll()
                                                .anyRequest().authenticated())
                                .oauth2ResourceServer(oauth2 -> oauth2
                                                .jwt(jwt -> {
                                                        jwt.jwtAuthenticationConverter(new JwtAuthConverter());
                                                        jwt.decoder(jwtDecoder());
                                                }));
                return http.build();
        }

        /** O Swagger só é público quando está ligado (SWAGGER_ENABLED): a porta fecha junto com o recurso. */
        private String[] publicRoutes() {
                List<String> routes = new ArrayList<>(List.of("/api/v1/auth/**", "/actuator/health"));
                if (environment.getProperty("springdoc.api-docs.enabled", Boolean.class, false)) {
                        routes.addAll(List.of("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"));
                }
                return routes.toArray(String[]::new);
        }

        /**
         * O Spring Boot registra todo bean Filter no contêiner de servlet. O RateLimitingFilter já roda
         * dentro da cadeia do Spring Security (addFilterBefore acima); sem desligar o registro do contêiner,
         * ele executaria duas vezes por requisição e gastaria duas fichas do mesmo balde (limite efetivo
         * pela metade). Fonte: Spring Boot, "Disable Registration of a Servlet or Filter".
         */
        @Bean
        public FilterRegistrationBean<RateLimitingFilter> rateLimitingFilterRegistration(RateLimitingFilter filter) {
                FilterRegistrationBean<RateLimitingFilter> registration = new FilterRegistrationBean<>(filter);
                registration.setEnabled(false);
                return registration;
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration configuration = new CorsConfiguration();
                configuration.setAllowedOriginPatterns(parseOrigins(allowedOrigins));
                configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
                configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-CSRF-Token", "Idempotency-Key"));
                configuration.setExposedHeaders(Arrays.asList("Retry-After"));
                configuration.setAllowCredentials(true);
                configuration.setMaxAge(3600L);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", configuration);
                return source;
        }

        /** Apara cada item e descarta vazios; lista vazia não permite nenhuma origem (nunca vira "*"). */
        static List<String> parseOrigins(String raw) {
                if (raw == null) {
                        return List.of();
                }
                return Arrays.stream(raw.split(","))
                                .map(String::trim)
                                .filter(origin -> !origin.isEmpty())
                                .toList();
        }

        /**
         * As chaves vêm do jwk-set-uri (endereço interno, sem consulta ao Keycloak no boot); o emissor é
         * conferido à parte. Sem isso o decoder montado à mão só confere assinatura e prazo.
         * Fonte: Spring Security, "OAuth 2.0 Resource Server JWT", JwtValidators.createDefaultWithIssuer.
         */
        @Bean
        public JwtDecoder jwtDecoder() {
                NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
                decoder.setJwtValidator(jwtValidator(issuerUri, clientId));
                return decoder;
        }

        /**
         * Emissor e prazo, mais o cliente que emitiu o token (azp). Sem isso, qualquer cliente do realm que
         * aceite senha direta (como o admin-cli) geraria token válido e contornaria o /auth/login do backend.
         * Token sem azp é recusado: o predicado recebe null e devolve falso.
         * Fonte: Spring Security, "OAuth 2.0 Resource Server JWT" (JwtClaimValidator com
         * DelegatingOAuth2TokenValidator); o Keycloak grava o cliente solicitante em azp.
         */
        static OAuth2TokenValidator<Jwt> jwtValidator(String issuerUri, String clientId) {
                OAuth2TokenValidator<Jwt> authorizedParty = new JwtClaimValidator<String>("azp", clientId::equals);
                return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuerUri),
                                authorizedParty);
        }
}
