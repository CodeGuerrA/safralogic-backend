package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.agrocalculator.application.facade.AgroCalculatorModuleFacadeImpl;
import com.safralogic.backend.modules.agrocalculator.infrastructure.config.AgroCalculatorDomainConfig;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * SMP em solo pouco tamponado (CALC-08) pela borda HTTP, com os calculadores reais: com
 * SMP acima de 6,3, MO e Al, a resposta traz a dose da tabela e a da equação lado a lado.
 */
@WebMvcTest(AgroCalculationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AgroCalculatorModuleFacadeImpl.class,
        AgroCalculatorDomainConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AgroCalculationControllerSmpLowBufferTest {

    private static final String SMP_URL = "/api/v1/agro-calculations/liming-smp";

    @Autowired
    private MockMvc mockMvc;

    /* Tabela 5.2: SMP 6,5 e pH 6,0 → 1,1; equação: -0,516 + 0,805 × 1,5 + 2,435 × 0,4 = 1,67 (Al 4 mmolc). */
    @Test
    void sandySoil_returnsTheTableAndTheEquationDoses() throws Exception {
        mockMvc.perform(post(SMP_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"smpIndex": 6.5, "targetPh": "PH_6_0", "limestonePrnt": 100,
                         "organicMatterPercent": 1.5, "aluminum": 4, "aluminumUnit": "MMOLC_DM3",
                         "stateUf": "RS"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dosePerHectareTons").value("1.10"))
                .andExpect(jsonPath("$.lowBuffer.requirementTons").value("1.67"))
                .andExpect(jsonPath("$.lowBuffer.dosePerHectareTons").value("1.67"))
                .andExpect(jsonPath("$.lowBuffer.aluminumCmolc").value("0.4"))
                .andExpect(jsonPath("$.lowBufferWarning").value(containsString("6,3")))
                .andExpect(jsonPath("$.steps[*].label").value(hasItem("NC pela MO e pelo Al, em solo pouco tamponado")))
                .andExpect(jsonPath("$.method.assumptions[*]").value(hasItem(containsString("item 5.2.1"))));
    }

    @Test
    void withoutOrganicMatter_theTableOnly() throws Exception {
        mockMvc.perform(post(SMP_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"smpIndex\": 6.5, \"targetPh\": \"PH_6_0\", \"limestonePrnt\": 100, \"aluminum\": 0.4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowBuffer").doesNotExist());
    }

    @Test
    void negativeOrganicMatter_isRejected() throws Exception {
        mockMvc.perform(post(SMP_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"smpIndex\": 6.5, \"targetPh\": \"PH_6_0\", \"limestonePrnt\": 100,"
                        + " \"organicMatterPercent\": -1, \"aluminum\": 0.4}"))
                .andExpect(status().isBadRequest());
    }
}
