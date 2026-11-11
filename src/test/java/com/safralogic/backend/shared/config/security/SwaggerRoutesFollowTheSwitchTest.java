package com.safralogic.backend.shared.config.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import com.safralogic.backend.modules.user.api.controller.AuthController;
import com.safralogic.backend.modules.user.application.facade.AuthFacade;
import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * As rotas do Swagger só ficam públicas quando o Swagger está ligado. Com o permitAll fixo, a porta
 * continuava aberta com o recurso desligado e voltava a servir o contrato no dia em que alguém o religasse
 * sem reler o SecurityConfig (ClaudeBrain, principios/secure-defaults.md, regra 2).
 */
class SwaggerRoutesFollowTheSwitchTest {

    private static final String JWK = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks";

    abstract static class Base {

        @Autowired
        MockMvc mockMvc;

        @MockitoBean
        AuthFacade authFacade;

        @MockitoBean
        RateLimitingFilter rateLimitingFilter;

        @BeforeEach
        void letRequestsThrough() throws Exception {
            doAnswer(invocation -> {
                invocation.getArgument(2, FilterChain.class).doFilter(invocation.getArgument(0, ServletRequest.class),
                        invocation.getArgument(1, ServletResponse.class));
                return null;
            }).when(rateLimitingFilter).doFilter(any(), any(), any());
        }
    }

    @Nested
    @WebMvcTest(AuthController.class)
    @Import({ SecurityConfig.class, JwtAuthConverter.class })
    @ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
    @TestPropertySource(properties = JWK)
    class SwitchedOffByDefault extends Base {

        @Test
        void theContractAndTheUiAskForAToken() throws Exception {
            mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @WebMvcTest(AuthController.class)
    @Import({ SecurityConfig.class, JwtAuthConverter.class })
    @ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
    @TestPropertySource(properties = { JWK, "springdoc.api-docs.enabled=true" })
    class SwitchedOn extends Base {

        @Test
        void theRoutesAreOpenAgain() throws Exception {
            // Neste recorte não há springdoc servindo a rota; o que se prova é que a segurança deixou passar.
            int answer = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getStatus();

            assertThat(answer).isNotIn(401, 403);
        }
    }
}
