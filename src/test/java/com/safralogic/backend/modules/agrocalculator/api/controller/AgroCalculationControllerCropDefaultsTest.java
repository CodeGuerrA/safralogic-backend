package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.agrocalculator.application.facade.AgroCalculatorModuleFacadeImpl;
import com.safralogic.backend.modules.agrocalculator.infrastructure.config.AgroCalculatorDomainConfig;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Alvo pela cultura do talhão (CALC-09) pela borda HTTP: o valor chega com a fonte, a falta
 * dele chega com o motivo e o PRNT nunca aparece.
 */
@WebMvcTest(AgroCalculationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AgroCalculatorModuleFacadeImpl.class,
        AgroCalculatorDomainConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AgroCalculationControllerCropDefaultsTest {

    private static final String URL = "/api/v1/agro-calculations/crop-defaults";

    @Autowired
    private MockMvc mockMvc;

    /* Tabela 5.1 (RS/SC): soja na linha do pH 6,0; CT 32: anual. */
    @Test
    void south_soybean_returnsTargetPhWithSource() throws Exception {
        mockMvc.perform(get(URL).param("uf", "RS").param("crop", "Soja").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.crop").value("SOYBEAN"))
                .andExpect(jsonPath("$.cropLabel").value("Soja"))
                .andExpect(jsonPath("$.liming.targetPh").value("PH_6_0"))
                .andExpect(jsonPath("$.liming.source").value("Manual RS/SC, 2016, Tabela 5.1"))
                .andExpect(jsonPath("$.gypsum.cropCycleType").value("ANNUAL"))
                .andExpect(jsonPath("$.gypsum.cycleSource").value(containsString("Circular Técnica 32")))
                .andExpect(jsonPath("$.gypsum.boletim100Crop").value("GENERAL"))
                .andExpect(jsonPath("$..limestonePrnt").doesNotExist());
    }

    /* Quadro 8.1: café, mt 25, X 3,5, Ve 60 — a linha inteira, para a tela preencher o mt e o X. */
    @Test
    void minasGerais_coffee_returnsTheQuadroRow() throws Exception {
        mockMvc.perform(get(URL).param("uf", "MG").param("crop", "café").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liming.limingCrop.code").value("COFFEE"))
                .andExpect(jsonPath("$.liming.limingCrop.maxAluminumSaturation").value(25))
                .andExpect(jsonPath("$.liming.limingCrop.requiredCalciumMagnesium").value("3.5"))
                .andExpect(jsonPath("$.liming.targetBaseSaturation").value(60))
                .andExpect(jsonPath("$.gypsum.cropCycleType").value("PERENNIAL"));
    }

    @Test
    void unknownCrop_returnsTheReason() throws Exception {
        mockMvc.perform(get(URL).param("uf", "GO").param("crop", "Quinoa").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.crop").doesNotExist())
                .andExpect(jsonPath("$.liming").doesNotExist())
                .andExpect(jsonPath("$.limingReason").value(containsString("Quinoa")));
    }

    @Test
    void withoutCrop_returnsTheReason() throws Exception {
        mockMvc.perform(get(URL).param("uf", "GO").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limingReason").value(containsString("não tem cultura")));
    }

    @Test
    void withoutLogin_isUnauthorized() throws Exception {
        mockMvc.perform(get(URL).param("uf", "RS").param("crop", "Soja"))
                .andExpect(status().isUnauthorized());
    }
}
