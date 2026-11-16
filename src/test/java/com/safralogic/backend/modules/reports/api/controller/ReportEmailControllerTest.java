package com.safralogic.backend.modules.reports.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.reports.application.exception.ProducerEmailMissingException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailAttachmentTooLargeException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailInProgressException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailRateLimitException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotFoundException;
import com.safralogic.backend.modules.reports.application.facade.ReportEmailFacade;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDraft;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailSender;
import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/** Contrato HTTP do e-mail do relatório: o destinatário nunca é parâmetro; erros com código estável. */
@WebMvcTest(ReportEmailController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class ReportEmailControllerTest {

    private static final String BODY = """
            {"subject": "Relatório - Talhão 12", "message": "Olá!\\n\\nSegue o relatório."}""";

    private static final java.util.concurrent.atomic.AtomicInteger IP = new java.util.concurrent.atomic.AtomicInteger();

    @Autowired private MockMvc mockMvc;

    /** Cada pedido vem de um IP próprio: o limite de envios é por IP e vale também aqui. */
    private static org.springframework.test.web.servlet.request.RequestPostProcessor freshIp() {
        return request -> {
            request.setRemoteAddr("198.51.100." + IP.incrementAndGet());
            return request;
        };
    }
    @MockitoBean private ReportEmailFacade reportFacade;

    @Test
    void send_is200_withTheRecipient_andPassesTheLoggedTechnicianAsSender() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenReturn(new ReportEmailDelivery("João Batista", "joao@fazenda.com"));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY)
                .with(jwt().jwt(t -> t.subject("ana").claim("name", "Carlos Técnico").claim("email",
                        "carlos@safralogic.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientName").value("João Batista"))
                .andExpect(jsonPath("$.recipientEmail").value("joao@fazenda.com"));

        ArgumentCaptor<ReportEmailSender> sender = ArgumentCaptor.forClass(ReportEmailSender.class);
        verify(reportFacade).send(eq(7L), eq("Relatório - Talhão 12"), eq("Olá!\n\nSegue o relatório."),
                sender.capture(), eq("ana"), isNull());
        org.assertj.core.api.Assertions.assertThat(sender.getValue())
                .isEqualTo(new ReportEmailSender("Carlos Técnico", "carlos@safralogic.com"));
    }

    @Test
    void send_ignoresAnyRecipientFieldTheClientSends() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenReturn(new ReportEmailDelivery("João Batista", "joao@fazenda.com"));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content("""
                        {"subject": "A", "message": "B", "to": "vitima@exemplo.com", "bcc": "x@y.com"}""")
                .with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientEmail").value("joao@fazenda.com"));
    }

    @Test
    void send_withLineBreakInTheSubject_is400_andSendsNothing() throws Exception {
        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content("{\"subject\": \"Oi\\nBcc: x@y.com\", \"message\": \"B\"}")
                .with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isBadRequest());
        verify(reportFacade, never()).send(any(), any(), any(), any(), any(), any());
    }

    @Test
    void send_withBlankOrTooLongFields_is400() throws Exception {
        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content("{\"subject\": \"  \", \"message\": \"B\"}").with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content("{\"subject\": \"A\", \"message\": \"" + "x".repeat(5001) + "\"}")
                .with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isBadRequest());
        verify(reportFacade, never()).send(any(), any(), any(), any(), any(), any());
    }

    @Test
    void send_ofAnotherUsersReport_is404() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("intruso"), any()))
                .thenThrow(new ReportNotFoundException(7L));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY)
                .with(jwt().jwt(t -> t.subject("intruso"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void send_withProducerWithoutEmail_is400_withStableCode() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenThrow(new ProducerEmailMissingException(3L));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY)
                .with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PRODUCER_EMAIL_MISSING"));
    }

    @Test
    void draft_is200_withRecipientAndAttachment() throws Exception {
        when(reportFacade.draft(7L, "ana"))
                .thenReturn(new ReportEmailDraft("João Batista", "joao@fazenda.com", "relatorio.pdf", 2048L, "Fazenda Boa Vista", "Talhão 12"));

        mockMvc.perform(get("/api/v1/reports/7/email").with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientEmail").value("joao@fazenda.com"))
                .andExpect(jsonPath("$.attachmentFileName").value("relatorio.pdf"))
                .andExpect(jsonPath("$.attachmentSizeBytes").value(2048))
                .andExpect(jsonPath("$.farmName").value("Fazenda Boa Vista"))
                .andExpect(jsonPath("$.fieldName").value("Talhão 12"));
    }

    @Test
    void preview_is200_withHtmlAndText() throws Exception {
        when(reportFacade.preview(eq(7L), any(), any(), any(), eq("ana")))
                .thenReturn(new RenderedReportEmail("Assunto", "<p>oi</p>", "oi"));

        mockMvc.perform(post("/api/v1/reports/7/email/preview").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.html").value("<p>oi</p>"))
                .andExpect(jsonPath("$.text").value("oi"));
    }

    @Test
    void draft_withoutToken_is401() throws Exception {
        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void send_passesTheIdempotencyKeyToTheFacade() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), eq("chave-12345678")))
                .thenReturn(new ReportEmailDelivery("João Batista", "joao@fazenda.com"));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .header("Idempotency-Key", "chave-12345678").content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isOk());
    }

    @Test
    void send_withMalformedIdempotencyKey_is400_andSendsNothing() throws Exception {
        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .header("Idempotency-Key", "curta").content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
        verify(reportFacade, never()).send(any(), any(), any(), any(), any(), any());
    }

    @Test
    void send_overTheUserQuota_is429_withRetryAfterAndItsOwnCode() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenThrow(new ReportEmailRateLimitException(42));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Retry-After", "42"))
                .andExpect(jsonPath("$.code").value("REPORT_EMAIL_RATE_LIMIT"));
    }

    @Test
    void send_withTheSameKeyStillRunning_is409() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenThrow(new ReportEmailInProgressException());

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REPORT_EMAIL_IN_PROGRESS"));
    }

    @Test
    void send_withAnAttachmentTooLargeForEmail_is422_withItsOwnCode() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenThrow(new ReportEmailAttachmentTooLargeException(7L, 20_000_000L, 15_728_640L));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REPORT_EMAIL_ATTACHMENT_TOO_LARGE"));
    }

    @Test
    void send_withAKeyUsedByAnotherBody_is422_withItsOwnCode() throws Exception {
        when(reportFacade.send(eq(7L), any(), any(), any(), eq("ana"), any()))
                .thenThrow(new com.safralogic.backend.modules.reports.application.exception.ReportEmailKeyReusedException());

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .header("Idempotency-Key", "chave-12345678").content(BODY)
                .with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REPORT_EMAIL_KEY_REUSED"));
    }
}
