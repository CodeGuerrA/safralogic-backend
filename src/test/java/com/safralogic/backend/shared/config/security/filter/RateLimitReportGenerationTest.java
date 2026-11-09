package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * O pedido de relatório pode chamar a IA paga e ocupa a fila compartilhada de montagem: fica no balde de IA
 * (15 por minuto por IP), não no geral de 300. Consultar e baixar relatório segue no geral.
 */
class RateLimitReportGenerationTest {

    private final RateLimitingFilter filter = new RateLimitingFilter();

    private int send(String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr("203.0.113.7");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void sixteenthReportRequestInAMinute_isRefused_butReadingReportsStillPasses() throws Exception {
        for (int i = 0; i < 15; i++) {
            assertThat(send("POST", "/api/v1/reports/generate")).as("pedido %d", i + 1).isEqualTo(200);
        }

        assertThat(send("POST", "/api/v1/reports/generate")).isEqualTo(429);
        assertThat(send("GET", "/api/v1/reports/9")).isEqualTo(200);
    }

    @Test
    void reportRequestWithAnEncodedLetter_stillCountsInTheAiBucket() throws Exception {
        // %67 é "g": o Spring decodifica e roteia para /generate, então o balde tem de ver o mesmo caminho.
        for (int i = 0; i < 15; i++) {
            send("POST", "/api/v1/reports/%67enerate");
        }

        assertThat(send("POST", "/api/v1/reports/generate")).isEqualTo(429);
    }
}
