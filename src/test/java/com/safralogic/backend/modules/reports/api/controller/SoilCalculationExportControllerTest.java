package com.safralogic.backend.modules.reports.api.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.reports.application.service.ExportSoilCalculationService;
import com.safralogic.backend.modules.reports.application.service.ExportSoilCalculationService.ExportedFile;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Exportação do cálculo pela borda HTTP (CALC-11): o PDF e o CSV saem como anexo com o
 * tipo certo, o emissor é o nome do token e outro usuário recebe 404.
 */
@WebMvcTest(SoilCalculationExportController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class SoilCalculationExportControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ExportSoilCalculationService exportService;

    @Test
    void pdf_isAnAttachment_issuedByTheTokenName() throws Exception {
        when(exportService.pdf(eq(10L), eq("user-1"), eq("Carlos Garcia")))
                .thenReturn(new ExportedFile("recomendacao-calculo-10.pdf", new byte[] { 37, 80, 68, 70 }));

        mockMvc.perform(get("/api/v1/reports/soil-calculations/10/pdf")
                .with(jwt().jwt(token -> token.subject("user-1").claim("name", "Carlos Garcia"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"recomendacao-calculo-10.pdf\""))
                .andExpect(content().bytes(new byte[] { 37, 80, 68, 70 }));
    }

    @Test
    void csv_isUtf8TextCsvAttachment() throws Exception {
        when(exportService.csv(7L, "user-1")).thenReturn(new ExportedFile("calculos-talhao-7.csv", new byte[] { 65 }));

        mockMvc.perform(get("/api/v1/reports/fields/7/soil-calculations/csv")
                .with(jwt().jwt(token -> token.subject("user-1"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"calculos-talhao-7.csv\""));
    }

    @Test
    void anotherUsersField_is404() throws Exception {
        when(exportService.csv(8L, "outro"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 8L));

        mockMvc.perform(get("/api/v1/reports/fields/8/soil-calculations/csv")
                .with(jwt().jwt(token -> token.subject("outro"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutLogin_is401() throws Exception {
        mockMvc.perform(get("/api/v1/reports/soil-calculations/10/pdf")).andExpect(status().isUnauthorized());
    }
}
