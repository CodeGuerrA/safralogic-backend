package com.safralogic.backend.modules.soilanalysis.api.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapperImpl;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.infrastructure.minio.exception.StorageObjectNotFoundException;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * A rota do PDF com os tratadores de erro reais: 404 só quando o laudo ou o arquivo não existe; falha de
 * comunicação com o storage é erro do servidor (antes, qualquer exceção virava 404 sem corpo).
 */
@WebMvcTest(SoilAnalysisController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, SoilAnalysisApiMapperImpl.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class SoilAnalysisControllerPdfTest {

    private static final String URL = "/api/v1/soil-analyses/pdf/laudo-1.pdf";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SoilAnalysisModuleFacade facade;

    @Test
    void pdf_ofTheUsersReport_isReturnedAsPdf() throws Exception {
        when(facade.getPdf("laudo-1.pdf", "agronomo-1"))
                .thenReturn(new ByteArrayInputStream("%PDF-1.7".getBytes()));

        mockMvc.perform(get(URL).with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().string("%PDF-1.7"));
    }

    @Test
    void pdf_unknownReportOrAnotherUsers_isNotFound() throws Exception {
        when(facade.getPdf("laudo-1.pdf", "agronomo-1")).thenThrow(new SoilAnalysisNotFoundException(null));

        mockMvc.perform(get(URL).with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void pdf_objectMissingInTheStorage_isNotFound() throws Exception {
        when(facade.getPdf("laudo-1.pdf", "agronomo-1"))
                .thenThrow(new StorageObjectNotFoundException("laudo-1.pdf", new RuntimeException("NoSuchKey")));

        mockMvc.perform(get(URL).with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void pdf_storageFailure_isAServerError_notNotFound() throws Exception {
        when(facade.getPdf("laudo-1.pdf", "agronomo-1"))
                .thenThrow(new StorageException("Falha ao buscar arquivo do MinIO: laudo-1.pdf"));

        mockMvc.perform(get(URL).with(jwt().jwt(builder -> builder.subject("agronomo-1"))))
                .andExpect(status().isInternalServerError());
    }
}
