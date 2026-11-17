package com.safralogic.backend.modules.reports.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.exception.ReportsInProgressLimitException;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade.ReportFile;
import com.safralogic.backend.modules.reports.domain.dto.ReportView;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Borda HTTP do relatório em segundo plano: o pedido responde 202 com o endereço da situação, a situação é
 * só do dono, e o PDF responde 409 com código estável enquanto não há arquivo.
 */
@WebMvcTest(ReportController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class ReportControllerTest {

    private static final String BODY = """
            {"farmId": 1, "fieldIds": [2], "type": "visit"}""";

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ReportModuleFacade reportFacade;

    private ReportView report(ReportStatus status, ReportFailureCode failure) {
        return ReportView.from(Report.builder().id(41L).farmId(1L).fieldId(2L).type(ReportType.VISIT).fileName("relatorio-visit.pdf")
                .objectKey("relatorios/41.pdf").generatedBy("ana").status(status).failureCode(failure).build());
    }

    @Test
    void request_is202_withTheStatusAddressInLocation() throws Exception {
        when(reportFacade.request(any(), eq("ana"), any())).thenReturn(report(ReportStatus.GENERATING, null));

        mockMvc.perform(post("/api/v1/reports/generate").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .with(jwt().jwt(token -> token.subject("ana"))))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "http://localhost/api/v1/reports/41"))
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.status").value("GENERATING"))
                .andExpect(jsonPath("$.failureCode").doesNotExist());
    }

    @Test
    void request_withThreeAlreadyGenerating_is429_withAStableCode_andNoInternalDetail() throws Exception {
        when(reportFacade.request(any(), eq("ana"), any())).thenThrow(new ReportsInProgressLimitException(3));

        mockMvc.perform(post("/api/v1/reports/generate").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .with(jwt().jwt(token -> token.subject("ana"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("REPORTS_IN_PROGRESS_LIMIT"))
                .andExpect(jsonPath("$.error").value("Relatórios em geração demais"));
    }

    @Test
    void status_ofTheOwner_is200_withTheFailureReason() throws Exception {
        when(reportFacade.findOwned(41L, "ana"))
                .thenReturn(Optional.of(report(ReportStatus.FAILED, ReportFailureCode.STORAGE_UNAVAILABLE)));

        mockMvc.perform(get("/api/v1/reports/41").with(jwt().jwt(token -> token.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureCode").value("STORAGE_UNAVAILABLE"));
    }

    @Test
    void status_ofAnotherUser_is404() throws Exception {
        when(reportFacade.findOwned(41L, "bruno")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/reports/41").with(jwt().jwt(token -> token.subject("bruno"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void pdf_whileGenerating_is409NotReady() throws Exception {
        when(reportFacade.openPdf(41L, "ana")).thenThrow(new ReportNotAvailableException(41L, ReportStatus.GENERATING));

        mockMvc.perform(get("/api/v1/reports/41/pdf").with(jwt().jwt(token -> token.subject("ana"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REPORT_NOT_READY"))
                .andExpect(jsonPath("$.error").value("Relatório ainda em geração"));
    }

    @Test
    void pdf_ofAFailedReport_is409Failed() throws Exception {
        when(reportFacade.openPdf(41L, "ana")).thenThrow(new ReportNotAvailableException(41L, ReportStatus.FAILED));

        mockMvc.perform(get("/api/v1/reports/41/pdf").with(jwt().jwt(token -> token.subject("ana"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REPORT_FAILED"));
    }

    @Test
    void pdf_ofAReadyReport_isTheAttachment() throws Exception {
        when(reportFacade.openPdf(41L, "ana"))
                .thenReturn(Optional.of(new ReportFile("relatorio-visit.pdf", new ByteArrayInputStream(new byte[] { 37, 80 }))));

        mockMvc.perform(get("/api/v1/reports/41/pdf").with(jwt().jwt(token -> token.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(new byte[] { 37, 80 }));
    }

    @Test
    void pdf_ofAnotherUser_is404() throws Exception {
        when(reportFacade.openPdf(41L, "bruno")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/reports/41/pdf").with(jwt().jwt(token -> token.subject("bruno"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutLogin_is401() throws Exception {
        mockMvc.perform(get("/api/v1/reports/41")).andExpect(status().isUnauthorized());
    }
}
