package com.safralogic.backend.modules.soilanalysis.api.controller;

import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapperImpl;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Os dois 409 do reprocessamento chegam com um código público estável: a tela decide pelo código
 * (pedir confirmação do force, ou avisar que a leitura já está rodando), não pelo texto da mensagem.
 */
@WebMvcTest(SoilAnalysisController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, SoilAnalysisApiMapperImpl.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class SoilAnalysisControllerExtractErrorsTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SoilAnalysisModuleFacade facade;

    @Test
    void extract_reviewedReport_retorna409ComCodigoPublico() throws Exception {
        doThrow(new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_ALREADY_REVIEWED,
                "Laudo 1 revisado")).when(facade).reextract(1L, false, "agronomo-1");

        mockMvc.perform(post("/api/v1/soil-analyses/1/extract")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOIL_ANALYSIS_ALREADY_REVIEWED"));
    }

    @Test
    void extract_readingInProgress_retorna409ComCodigoPublico() throws Exception {
        doThrow(new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS,
                "Laudo 1 já está em leitura")).when(facade).reextract(1L, false, "agronomo-1");

        mockMvc.perform(post("/api/v1/soil-analyses/1/extract")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS"));
    }

    @Test
    void extract_reportNotFound_retorna404SemCodigoPublico() throws Exception {
        doThrow(new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_NOT_FOUND, "Laudo 1"))
                .when(facade).reextract(1L, false, "agronomo-1");

        mockMvc.perform(post("/api/v1/soil-analyses/1/extract")
                .with(csrf())
                .with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").doesNotExist());
    }
}
