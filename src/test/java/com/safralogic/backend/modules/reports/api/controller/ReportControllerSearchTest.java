package com.safralogic.backend.modules.reports.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.reports.application.exception.ReportSearchTooLongException;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade;
import com.safralogic.backend.modules.reports.domain.dto.ReportView;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/** GET /reports/paged com o parâmetro q: vai para a facade com o dono do token; texto longo demais é 400. */
@WebMvcTest(ReportController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class ReportControllerSearchTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ReportModuleFacade reportFacade;

    private ReportView report() {
        return ReportView.from(Report.builder().id(41L).farmId(1L).fieldId(2L).type(ReportType.VISIT).fileName("relatorio-visit.pdf")
                .objectKey("relatorios/41.pdf").generatedBy("ana").status(ReportStatus.READY).build());
    }

    @Test
    void listReportsPaged_termWithAccent_repassaTermoEDono() throws Exception {
        when(reportFacade.listOwned(eq("ana"), eq("açaí"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(report())));

        mockMvc.perform(get("/api/v1/reports/paged").param("q", "açaí")
                .with(jwt().jwt(b -> b.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(41));
    }

    @Test
    void listReportsPaged_noTerm_repassaNulo() throws Exception {
        when(reportFacade.listOwned(eq("ana"), eq((String) null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(report())));

        mockMvc.perform(get("/api/v1/reports/paged").with(jwt().jwt(b -> b.subject("ana"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(41));
    }

    @Test
    void listReportsPaged_termTooLong_retorna400ComMensagemEmPortugues() throws Exception {
        when(reportFacade.listOwned(eq("ana"), any(), any(Pageable.class))).thenThrow(new ReportSearchTooLongException());

        mockMvc.perform(get("/api/v1/reports/paged").param("q", "a".repeat(ReportModuleFacade.MAX_SEARCH_LENGTH + 1))
                .with(jwt().jwt(b -> b.subject("ana"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REPORT_SEARCH_TOO_LONG"))
                .andExpect(jsonPath("$.error").value("Busca longa demais"))
                .andExpect(jsonPath("$.messages[0]").value("A busca aceita no máximo " + ReportModuleFacade.MAX_SEARCH_LENGTH + " caracteres. Digite menos."));
    }
}
