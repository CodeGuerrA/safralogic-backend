package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.agrocalculator.application.service.GenerateSoilDiagnosisService;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilDiagnosis;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/** O botão "Gerar diagnóstico" pela borda HTTP (INT-02): em nome do token; laudo alheio é 404. */
@WebMvcTest(SoilDiagnosisController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class SoilDiagnosisControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private GenerateSoilDiagnosisService diagnosisService;

    @Test
    void gera_emNomeDoToken_eDevolveOGeradoEAsPendencias() throws Exception {
        when(diagnosisService.generate(14L, "user-1")).thenReturn(new SoilDiagnosis(
                List.of(new SoilDiagnosis.Generated(AgronomicMethod.LIMING_BASE_SATURATION, 31L,
                        "camada de 0 a 20 cm")),
                List.of("Gesso: a camada de 20 a 40 cm não tem argila lida.")));

        mockMvc.perform(post("/api/v1/soil-analyses/14/diagnosis").with(csrf()).with(jwt().jwt(t -> t.subject("user-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generated[0].method").value("LIMING_BASE_SATURATION"))
                .andExpect(jsonPath("$.generated[0].calculationId").value(31))
                .andExpect(jsonPath("$.generated[0].layer").value("camada de 0 a 20 cm"))
                .andExpect(jsonPath("$.pending[0]").value("Gesso: a camada de 20 a 40 cm não tem argila lida."));
    }

    @Test
    void laudoDeOutroUsuario_e404() throws Exception {
        when(diagnosisService.generate(14L, "outro")).thenThrow(new SoilAnalysisNotFoundException(14L));

        mockMvc.perform(post("/api/v1/soil-analyses/14/diagnosis").with(csrf()).with(jwt().jwt(t -> t.subject("outro"))))
                .andExpect(status().isNotFound());
    }
}
