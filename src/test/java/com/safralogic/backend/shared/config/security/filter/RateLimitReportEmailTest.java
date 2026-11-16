package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** O envio de e-mail do relatório tem balde próprio (5 por minuto por IP); prévia e consulta seguem no geral. */
class RateLimitReportEmailTest {

    private final RateLimitingFilter filter = new RateLimitingFilter();

    private int send(String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr("203.0.113.9");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void sixthSendInAMinute_isRefused_butPreviewAndDraftStillPass() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(send("POST", "/api/v1/reports/7/email")).as("envio %d", i + 1).isEqualTo(200);
        }

        assertThat(send("POST", "/api/v1/reports/7/email")).isEqualTo(429);
        assertThat(send("POST", "/api/v1/reports/7/email/preview")).isEqualTo(200);
        assertThat(send("GET", "/api/v1/reports/7/email")).isEqualTo(200);
    }
}
