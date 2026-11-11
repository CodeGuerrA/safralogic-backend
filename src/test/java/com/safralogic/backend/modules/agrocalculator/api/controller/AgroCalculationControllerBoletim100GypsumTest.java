package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
 * Gesso pelo Boletim 100 (CALC-05) pela borda HTTP, com a facade e os calculadores
 * reais: a dose da fórmula chega ao JSON, a região escolhe o aviso e a tela
 * descobre o método de gesso de SP pela região.
 */
@WebMvcTest(AgroCalculationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AgroCalculatorModuleFacadeImpl.class,
        AgroCalculatorDomainConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AgroCalculationControllerBoletim100GypsumTest {

    private static final String GYPSUM_URL = "/api/v1/agro-calculations/gypsum-boletim-100";

    /** Café em SP: argila 600 g/kg → 6 × 600 = 3.600 kg/ha; Ca 3 mmolc < 4 indica. */
    private static final String COFFEE_IN_SP = """
            {"clayContent": 600, "clayUnit": "G_KG", "crop": "COFFEE",
             "subsurfaceAluminumSaturation": 45, "subsurfaceCalcium": 3, "calciumUnit": "MMOLC_DM3",
             "stateUf": "%s"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void calculate_coffeeInSaoPaulo_returnsTheDoseWithoutWarning() throws Exception {
        mockMvc.perform(post(GYPSUM_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(COFFEE_IN_SP.formatted("SP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dosePerHectareKg").value("3600"))
                .andExpect(jsonPath("$.recommendation").value("RECOMMENDED"))
                .andExpect(jsonPath("$.recommendationReason").value(containsString("4 mmolc/dm³")))
                .andExpect(jsonPath("$.regionWarning").doesNotExist())
                .andExpect(jsonPath("$.steps[0].formula").value("m% > 50 ou Ca < 4 mmolc/dm³ na camada de 20-40 cm"))
                .andExpect(jsonPath("$.method.code").value("GYPSUM_BOLETIM_100"))
                .andExpect(jsonPath("$.method.source").value(containsString("Boletim Técnico, 100")));
    }

    @Test
    void calculate_outsideSaoPaulo_warnsThatTheCalibrationIsPaulista() throws Exception {
        mockMvc.perform(post(GYPSUM_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(COFFEE_IN_SP.formatted("GO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regionWarning").value(containsString("São Paulo")));
    }

    @Test
    void calculate_withoutClayOrWithUnknownCrop_isRejected() throws Exception {
        mockMvc.perform(post(GYPSUM_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clayUnit\": \"G_KG\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(GYPSUM_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clayContent\": 600, \"clayUnit\": \"G_KG\", \"crop\": \"BANANA\"}"))
                .andExpect(status().isBadRequest());
    }

    /* A tela lista as culturas com o limite de alumínio do manual, sem copiar a regra. */
    @Test
    void listCrops_returnsTheBoletimLimits() throws Exception {
        mockMvc.perform(get("/api/v1/agro-calculations/gypsum-boletim-100-crops").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].code").value("GENERAL"))
                .andExpect(jsonPath("$[0].maxAluminumSaturation").value("40"))
                .andExpect(jsonPath("$[2].code").value("COFFEE"))
                .andExpect(jsonPath("$[2].label").value("Café"))
                .andExpect(jsonPath("$[2].maxAluminumSaturation").value("50"));
    }

    @Test
    void region_tellsTheGypsumMethodOfEachState() throws Exception {
        mockMvc.perform(get("/api/v1/agro-calculations/regions/SP").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gypsumMethod").value("GYPSUM_BOLETIM_100"));
        mockMvc.perform(get("/api/v1/agro-calculations/regions/GO").with(jwt()))
                .andExpect(jsonPath("$.gypsumMethod").value("GYPSUM_CLAY_CONTENT"));
        mockMvc.perform(get("/api/v1/agro-calculations/regions/RS").with(jwt()))
                .andExpect(jsonPath("$.gypsumMethod").doesNotExist());
    }
}
