package com.safralogic.backend.modules.reports.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import com.safralogic.backend.modules.reports.application.exception.ReportNotFoundException;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Delivery;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Draft;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Sender;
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
    @MockitoBean private ReportModuleFacade reportFacade;

    @Test
    void send_is200_withTheRecipient_andPassesTheLoggedTechnicianAsSender() throws Exception {
        when(reportFacade.sendEmail(eq(7L), any(), any(), any(), eq("ana")))
                .thenReturn(new Delivery("João Batista", "joao@fazenda.com"));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY)
                .with(jwt().jwt(t -> t.subject("ana").claim("name", "Carlos Técnico").claim("email",
                        "carlos@safralogic.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientName").value("João Batista"))
                .andExpect(jsonPath("$.recipientEmail").value("joao@fazenda.com"));

        ArgumentCaptor<Sender> sender = ArgumentCaptor.forClass(Sender.class);
        verify(reportFacade).sendEmail(eq(7L), eq("Relatório - Talhão 12"), eq("Olá!\n\nSegue o relatório."),
                sender.capture(), eq("ana"));
        org.assertj.core.api.Assertions.assertThat(sender.getValue())
                .isEqualTo(new Sender("Carlos Técnico", "carlos@safralogic.com"));
    }

    @Test
    void send_ignoresAnyRecipientFieldTheClientSends() throws Exception {
        when(reportFacade.sendEmail(eq(7L), any(), any(), any(), eq("ana")))
                .thenReturn(new Delivery("João Batista", "joao@fazenda.com"));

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
        verify(reportFacade, never()).sendEmail(any(), any(), any(), any(), any());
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
        verify(reportFacade, never()).sendEmail(any(), any(), any(), any(), any());
    }

    @Test
    void send_ofAnotherUsersReport_is404() throws Exception {
        when(reportFacade.sendEmail(eq(7L), any(), any(), any(), eq("intruso")))
                .thenThrow(new ReportNotFoundException(7L));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY)
                .with(jwt().jwt(t -> t.subject("intruso"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void send_withProducerWithoutEmail_is400_withStableCode() throws Exception {
        when(reportFacade.sendEmail(eq(7L), any(), any(), any(), eq("ana")))
                .thenThrow(new ProducerEmailMissingException(3L));

        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY)
                .with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PRODUCER_EMAIL_MISSING"));
    }

    @Test
    void draft_is200_withRecipientAndAttachment() throws Exception {
        when(reportFacade.emailDraft(7L, "ana"))
                .thenReturn(new Draft("João Batista", "joao@fazenda.com", "relatorio.pdf", 2048L, "Fazenda Boa Vista", "Talhão 12"));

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
        when(reportFacade.previewEmail(eq(7L), any(), any(), any(), eq("ana")))
                .thenReturn(new RenderedReportEmail("Assunto", "<p>oi</p>", "oi"));

        mockMvc.perform(post("/api/v1/reports/7/email/preview").contentType(MediaType.APPLICATION_JSON).with(freshIp())
                .content(BODY).with(jwt().jwt(t -> t.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.html").value("<p>oi</p>"))
                .andExpect(jsonPath("$.text").value("oi"));
    }

    @Test
    void withoutToken_is401() throws Exception {
        mockMvc.perform(post("/api/v1/reports/7/email").contentType(MediaType.APPLICATION_JSON).with(freshIp()).content(BODY))
                .andExpect(status().isUnauthorized());
    }
}
