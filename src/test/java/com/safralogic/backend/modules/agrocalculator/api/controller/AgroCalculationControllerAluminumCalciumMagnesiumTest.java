package com.safralogic.backend.modules.agrocalculator.api.controller;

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
 * Calagem de Minas Gerais pela borda HTTP, com a facade e os calculadores reais:
 * o que interessa é o número do exemplo do manual chegar ao JSON e o que o
 * agrônomo recebe quando manda uma cultura ou um valor que não serve.
 */
@WebMvcTest(AgroCalculationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AgroCalculatorModuleFacadeImpl.class,
        AgroCalculatorDomainConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AgroCalculationControllerAluminumCalciumMagnesiumTest {

    private static final String LIMING_URL = "/api/v1/agro-calculations/liming-aluminum-calcium-magnesium";

    /** Exemplo resolvido do cafeeiro na 5ª Aproximação: NC 4,94 t/ha. */
    private static final String MANUAL_EXAMPLE = """
            {"sample": {"calcium": 0.1, "magnesium": 0.1, "potassium": 0.01, "aluminum": 0.8,
                        "potentialAcidity": 7.8, "unit": "CMOLC_DM3"},
             "clayContent": 60, "maxAluminumSaturation": 25, "requiredCalciumMagnesium": 3.5,
             "limestonePrnt": 100, "stateUf": "MG"%s}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void calculate_manualExample_returnsTheRequirementWithoutSaving() throws Exception {
        mockMvc.perform(post(LIMING_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(MANUAL_EXAMPLE.formatted("")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requirementTons").value("4.94"))
                .andExpect(jsonPath("$.dosePerHectareTons").value("4.94"))
                .andExpect(jsonPath("$.bufferCapacitySource").value("CLAY"))
                .andExpect(jsonPath("$.regionWarning").doesNotExist())
                .andExpect(jsonPath("$.crop").doesNotExist())
                .andExpect(jsonPath("$.steps").isNotEmpty())
                .andExpect(jsonPath("$.method.code").value("LIMING_ALUMINUM_CALCIUM_MAGNESIUM"));
    }

    @Test
    void calculate_cropFillsTheValuesNotInformed_andReturnsTheCrop() throws Exception {
        String withoutMtAndX = """
                {"sample": {"calcium": 0.1, "magnesium": 0.1, "potassium": 0.01, "aluminum": 0.8,
                            "potentialAcidity": 7.8, "unit": "CMOLC_DM3"},
                 "clayContent": 60, "limestonePrnt": 100, "crop": "COFFEE"}
                """;

        mockMvc.perform(post(LIMING_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(withoutMtAndX))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requirementTons").value("4.94"))
                .andExpect(jsonPath("$.crop.code").value("COFFEE"))
                .andExpect(jsonPath("$.crop.label").value("Café"))
                .andExpect(jsonPath("$.cropWarnings").isArray());
    }

    @Test
    void calculate_unknownCrop_isABadRequest() throws Exception {
        mockMvc.perform(post(LIMING_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(MANUAL_EXAMPLE.formatted(", \"crop\": \"BANANEIRA_INEXISTENTE\"")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void calculate_requiredCalciumMagnesiumAboveTheManualRange_isABadRequest() throws Exception {
        mockMvc.perform(post(LIMING_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(MANUAL_EXAMPLE.formatted("").replace("\"requiredCalciumMagnesium\": 3.5",
                        "\"requiredCalciumMagnesium\": 6")))
                .andExpect(status().isBadRequest());
    }

    /* Argila em g/kg (padrão Embrapa de laudo): o backend converte, 600 g/kg = 60% → mesma NC do manual. */
    @Test
    void calculate_clayInGramsPerKilogram_isConvertedByTheBackend() throws Exception {
        mockMvc.perform(post(LIMING_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(MANUAL_EXAMPLE.formatted(", \"clayUnit\": \"G_KG\"").replace("\"clayContent\": 60,",
                        "\"clayContent\": 600,")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bufferCapacity").value("3.00"))
                .andExpect(jsonPath("$.requirementTons").value("4.94"));
    }

    @Test
    void calculate_withoutClayAndRemainingPhosphorus_isABadRequest() throws Exception {
        mockMvc.perform(post(LIMING_URL)
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(MANUAL_EXAMPLE.formatted("").replace("\"clayContent\": 60,", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listLimingCrops_returnsTheWholeTableInTheManualOrder() throws Exception {
        mockMvc.perform(get("/api/v1/agro-calculations/liming-crops").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(62))
                .andExpect(jsonPath("$[0].code").value("UPLAND_RICE"))
                .andExpect(jsonPath("$[?(@.code == 'COFFEE')].maxAluminumSaturation").value(25))
                .andExpect(jsonPath("$[?(@.code == 'COFFEE')].requiredCalciumMagnesium").value("3.5"))
                .andExpect(jsonPath("$[?(@.code == 'COFFEE')].targetBaseSaturation").value(60))
                .andExpect(jsonPath("$[?(@.code == 'COFFEE')].label").value("Café"))
                .andExpect(jsonPath("$[?(@.code == 'SUGARCANE')].maxDosePerApplicationTons").value("10"));
    }

    @Test
    void regionOf_minasGerais_returnsTheRegionAndBothAcceptedMethods() throws Exception {
        mockMvc.perform(get("/api/v1/agro-calculations/regions/MG").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("MINAS_GERAIS"))
                .andExpect(jsonPath("$.limingMethod").value("LIMING_BASE_SATURATION"))
                .andExpect(jsonPath("$.acceptedLimingMethods[0]").value("LIMING_BASE_SATURATION"))
                .andExpect(jsonPath("$.acceptedLimingMethods[1]").value("LIMING_ALUMINUM_CALCIUM_MAGNESIUM"));
    }
}
