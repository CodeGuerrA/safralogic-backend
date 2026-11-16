package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Só o que prova credencial ou token em /v1/users fica no limite de autenticação (10/min por IP). As
 * leituras vão ao limite geral (300/min): o perfil consulta a troca pendente a cada volta de foco.
 */
class RateLimitUsersRoutesTest {

    private int send(RateLimitingFilter filter, String ip, String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    private void exhaustWith(RateLimitingFilter filter, String ip, String method, String path) throws Exception {
        for (int i = 0; i < 10; i++) {
            assertThat(send(filter, ip, method, path)).as("pedido %d", i + 1).isEqualTo(200);
        }
        assertThat(send(filter, ip, method, path)).as("11o pedido").isEqualTo(429);
    }

    @Test
    void routesThatProveACredentialOrToken_stayInTheAuthLimit() throws Exception {
        exhaustWith(new RateLimitingFilter(), "203.0.113.1", "POST", "/api/v1/users/u1/email-change");
        exhaustWith(new RateLimitingFilter(), "203.0.113.2", "POST", "/api/v1/users/email-change/confirm");
        exhaustWith(new RateLimitingFilter(), "203.0.113.3", "POST", "/api/v1/users/email-change/cancel");
        exhaustWith(new RateLimitingFilter(), "203.0.113.4", "PUT", "/api/v1/users/u1/set-password");
        exhaustWith(new RateLimitingFilter(), "203.0.113.5", "PATCH", "/api/v1/users/u1/password");
        exhaustWith(new RateLimitingFilter(), "203.0.113.6", "POST", "/api/v1/auth/login");
    }

    @Test
    void readingThePendingChange_isInTheGeneralLimit_andDoesNotSpendTheAuthOne() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();
        String ip = "203.0.113.7";
        for (int i = 0; i < 50; i++) {
            assertThat(send(filter, ip, "GET", "/api/v1/users/u1/email-change")).as("leitura %d", i + 1).isEqualTo(200);
        }
        // O saldo de autenticação está intacto: os 10 pedidos de troca ainda passam
        for (int i = 0; i < 10; i++) {
            assertThat(send(filter, ip, "POST", "/api/v1/users/u1/email-change")).isEqualTo(200);
        }
        assertThat(send(filter, ip, "POST", "/api/v1/users/u1/email-change")).isEqualTo(429);
        // E a leitura segue passando
        assertThat(send(filter, ip, "GET", "/api/v1/users/u1/email-change")).isEqualTo(200);
    }

    @Test
    void ownCancelAndTheOldRoute_areNotCredentialChecks() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();
        for (int i = 0; i < 20; i++) {
            assertThat(send(filter, "203.0.113.8", "DELETE", "/api/v1/users/u1/email-change")).isEqualTo(200);
        }
    }
}
