package com.safralogic.backend.shared.config.security;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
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

        @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
        private String jwkSetUri;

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
                                                .requestMatchers(
                                                                "/v3/api-docs/**",
                                                                "/swagger-ui/**",
                                                                "/swagger-ui.html",
                                                                "/api/v1/auth/**",
                                                                "/api/v1/test/minio/**",
                                                                "/api/v1/visits/photos/**",
                                                                "/api/v1/soil-analyses/pdf/**",
                                                                "/api/v1/reports/test-pdf",
                                                                "/actuator/health")
                                                .permitAll()

                                                // Criação de usuário liberada para permitir o cadastro inicial sem
                                                // autenticação prévia.
                                                // Apenas o POST raiz é liberado; os demais verbos/sub-rotas continuam
                                                // protegidos.
                                                .requestMatchers(HttpMethod.POST, "/api/v1/users")
                                                .permitAll()
                                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/set-password")
                                                .permitAll()
                                                .anyRequest().authenticated())
                                .oauth2ResourceServer(oauth2 -> oauth2
                                                .jwt(jwt -> {
                                                        jwt.jwtAuthenticationConverter(new JwtAuthConverter());
                                                        jwt.decoder(jwtDecoder());
                                                }));
                return http.build();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration configuration = new CorsConfiguration();
                configuration.setAllowedOriginPatterns(Arrays.asList(
                                "http://localhost:5173",
                                "http://localhost:3000",
                                "http://localhost:5500",
                                "http://localhost:5501",
                                "http://127.0.0.1:5501",
                                "http://127.0.0.1:5500"));
                configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
                configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-CSRF-Token"));
                configuration.setAllowCredentials(true);
                configuration.setMaxAge(3600L);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", configuration);
                return source;
        }

        @Bean
        public JwtDecoder jwtDecoder() {
                return NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        }
}
