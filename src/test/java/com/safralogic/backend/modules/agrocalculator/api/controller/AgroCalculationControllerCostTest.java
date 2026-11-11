package com.safralogic.backend.modules.agrocalculator.api.controller;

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
 * Custo da correção (CALC-10) pela borda HTTP, com os calculadores reais: com preço, o custo
 * chega ao JSON e à fita; sem preço, o contrato fica como antes; frete sem preço é recusado.
 */
@WebMvcTest(AgroCalculationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AgroCalculatorModuleFacadeImpl.class,
        AgroCalculatorDomainConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AgroCalculationControllerCostTest {

    /* Tabela 5.2: SMP 5,7 e pH 6,0 → 4,8 t/ha com PRNT 80 → 6,00 t/ha; 10 ha → 60,00 t. */
    private static final String SMP = """
            {"smpIndex": 5.7, "targetPh": "PH_6_0", "limestonePrnt": 80, "areaHectares": 10%s}
            """;

    @Autowired
    private MockMvc mockMvc;

    /* Posto 180 + 20 = 200; efetiva 200 × 100 / 80 = 250,00; 6,00 × 200 = 1.200,00/ha; 60,00 × 200 = 12.000,00. */
    @Test
    void limingWithPriceAndFreight_returnsTheCost() throws Exception {
        mockMvc.perform(post("/api/v1/agro-calculations/liming-smp")
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(SMP.formatted(", \"price\": {\"pricePerTon\": 180, \"freightPerTon\": 20}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dosePerHectareTons").value("6.00"))
                .andExpect(jsonPath("$.cost.deliveredPricePerTon").value("200.00"))
                .andExpect(jsonPath("$.cost.effectiveTonCost").value("250.00"))
                .andExpect(jsonPath("$.cost.costPerHectare").value("1200.00"))
                .andExpect(jsonPath("$.cost.totalCost").value("12000.00"))
                .andExpect(jsonPath("$.steps[*].label").value(hasItem("Custo do talhão")));
    }

    @Test
    void withoutPrice_theContractIsUnchanged() throws Exception {
        mockMvc.perform(post("/api/v1/agro-calculations/liming-smp")
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(SMP.formatted("")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cost").doesNotExist());
    }

    /* Gesso CT 32, anual, argila 35%: 1.750 kg/ha → 1,75 × 150 = 262,50/ha. */
    @Test
    void gypsumWithPrice_returnsTheCostWithoutEffectiveTon() throws Exception {
        mockMvc.perform(post("/api/v1/agro-calculations/gypsum")
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"clayContent": 35, "clayUnit": "PERCENT", "cropCycleType": "ANNUAL",
                         "price": {"pricePerTon": 150}}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cost.costPerHectare").value("262.50"))
                .andExpect(jsonPath("$.cost.effectiveTonCost").doesNotExist());
    }

    @Test
    void freightWithoutPrice_orNegativePrice_isRejected() throws Exception {
        mockMvc.perform(post("/api/v1/agro-calculations/liming-smp")
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(SMP.formatted(", \"price\": {\"freightPerTon\": 20}")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/agro-calculations/liming-smp")
                .with(csrf())
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(SMP.formatted(", \"price\": {\"pricePerTon\": -5}")))
                .andExpect(status().isBadRequest());
    }
}
