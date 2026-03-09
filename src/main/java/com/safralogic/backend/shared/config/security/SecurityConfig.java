package com.safralogic.backend.shared.config.security;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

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

        private final com.safralogic.backend.shared.config.security.filter.RateLimitingFilter rateLimitingFilter;

        @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
        private String jwkSetUri;

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                http
                                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                                .addFilterBefore(rateLimitingFilter,
                                                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                                // CSRF desabilitado pois a API é Stateless e usa JWT para autenticação.
                                // Tokens JWT são passados no header Authorization, não via cookies de sessão,
                                // mitigando ataques CSRF tradicionais.
                                .csrf(csrf -> csrf.disable())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth

                                                // ===== ENDPOINTS PUBLICOS (sem autenticacao) =====

                                                // Registro de usuario - permite criar conta sem estar logado
                                                .requestMatchers(HttpMethod.POST, "/api/v1/users").permitAll()
                                                // Definir senha permanente - usuario usa apos receber senha temporaria
                                                // por email
                                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/password").permitAll()
                                                // Login - gera access token e refresh token
                                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                                                // Refresh token - renova access token expirado sem precisar de login
                                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/refresh-token")
                                                .permitAll()
                                                // Esqueceu senha - envia email com link de redefinicao
                                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/forgot-password")
                                                .permitAll()
                                                // Reset senha - redefine senha usando token recebido por email
                                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/reset-password")
                                                .permitAll()
                                                // Definir senha inicial - usuario usa apos receber senha temporaria por
                                                // email
                                                .requestMatchers(HttpMethod.POST, "/api/v1/users/initial-password")
                                                .permitAll()

                                                // Documentacao Swagger e health check do Spring Actuator
                                                .requestMatchers(
                                                                "/swagger-ui/**",
                                                                "/swagger-ui.html",
                                                                "/v3/api-docs/**",
                                                                "/actuator/health",
                                                                "/actuator/info")
                                                .permitAll()

                                                // Gerenciamento de Agentes de IA
                                                .requestMatchers("/v1/agent/**").authenticated()

                                                // ===== ENDPOINTS PRIVADOS (requerem Bearer token JWT) =====
                                                // Gerenciamento de Produtores
                                                .requestMatchers("/api/v1/producers/**").authenticated()

                                                // Gerenciamento de Fazendas
                                                .requestMatchers("/api/v1/farms/**").authenticated()

                                                // Gerenciamento de Talhões
                                                .requestMatchers("/api/v1/fields/**").authenticated()

                                                // Gerenciamento de Operações
                                                .requestMatchers("/api/v1/operations/**").authenticated()

                                                // Biblioteca Agrícola (Refatorada na Fase 1)
                                                .requestMatchers("/api/v1/agricultural-libraries/**").authenticated()

                                                // Configurações de Usuário (autenticado)
                                                // DELETE /api/v1/users/{id} - deletar usuario (autenticado)
                                                // PUT /api/v1/users/{id}/role - atribuir role (ADMIN only via
                                                // @PreAuthorize)
                                                // DELETE /api/v1/users/{id}/role - remover role (ADMIN only via
                                                // @PreAuthorize)
                                                // POST /api/v1/auth/logout - logout (autenticado)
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
