package com.safralogic.backend.modules.ndvi.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.ndvi.application.service.GetFieldVegetationService;
import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.model.FieldVegetation;
import com.safralogic.backend.modules.ndvi.domain.model.PeriodSeries;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler;
import com.safralogic.backend.shared.exception.handler.GenericExceptionHandler;
import com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler;
import com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler;

@WebMvcTest(NdviController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class NdviControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetFieldVegetationService service;
    @MockitoBean
    private ValidationExceptionHandler validationHandler;
    @MockitoBean
    private BusinessExceptionHandler businessHandler;
    @MockitoBean
    private SecurityExceptionHandler securityHandler;
    @MockitoBean
    private PersistenceExceptionHandler persistenceHandler;
    @MockitoBean
    private GenericExceptionHandler genericHandler;

    @Test
    void getSeries_returnsTheSeriesOfTheField() throws Exception {
        PeriodSeries current = new PeriodSeries("Soja 2025/26", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 16),
                List.of(new VegetationObservation(LocalDate.of(2026, 11, 5), 0.81234, 0.7, ObservationQuality.CLEAR,
                        "S2B_x", 25)),
                1, 1, 0);
        when(service.execute(eq(7L), eq("user-a"), any(), any())).thenReturn(FieldVegetation.available(
                new VegetationSource("Sentinel-2 L2A", 10),
                new ReadingArea(new GeoPoint(-13.45, -56.08), 50.0, -13.450225, -56.080232, -13.449775, -56.079768),
                current, null, Instant.parse("2026-11-16T12:00:00Z")));

        mockMvc.perform(get("/api/v1/ndvi/fields/7/series")
                .with(jwt().jwt(builder -> builder.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availability").value("AVAILABLE"))
                .andExpect(jsonPath("$.source.resolutionMeters").value(10))
                .andExpect(jsonPath("$.current.partial").value(false))
                .andExpect(jsonPath("$.current.observations[0].ndvi").value(0.812))
                .andExpect(jsonPath("$.current.observations[0].quality").value("CLEAR"))
                .andExpect(jsonPath("$.current.observations[0].pixels").value(25))
                .andExpect(jsonPath("$.readingArea.sideMeters").value(50.0))
                .andExpect(jsonPath("$.readingArea.south").value(-13.450225))
                .andExpect(jsonPath("$.readingArea.west").value(-56.080232))
                .andExpect(jsonPath("$.readingArea.north").value(-13.449775))
                .andExpect(jsonPath("$.readingArea.east").value(-56.079768));
    }

    @Test
    void getSeries_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/ndvi/fields/7/series")).andExpect(status().isUnauthorized());
    }
}
