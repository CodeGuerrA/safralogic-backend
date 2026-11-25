package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;

import tools.jackson.databind.json.JsonMapper;

/**
 * A escala do número faz parte da recomendação: a calculadora arredonda a dose
 * para 2 casas pela NBR 5891, e "3.00 t/ha" não pode chegar ao navegador como 3.
 * Número JSON perde a escala no JSON.parse do navegador; texto não. Por isso
 * todo BigDecimal das respostas da calculadora sai como texto.
 *
 * Usa o JsonMapper da aplicação (@JsonTest), o mesmo do conversor HTTP no Boot 4 (Jackson 3).
 */
@JsonTest(properties = "spring.autoconfigure.exclude="
        // O spring-boot-starter-classic (ponte da migração) traz os módulos Gson e Jsonb sem as bibliotecas: sem o
        // Gson/Jsonb de verdade no classpath, os testers deles quebram a criação do contexto. Só o Jackson interessa aqui.
        + "org.springframework.boot.gson.autoconfigure.GsonTesterTestAutoConfiguration,"
        + "org.springframework.boot.jsonb.autoconfigure.JsonbTesterTestAutoConfiguration")
class CalculationResponseScaleJsonTest {

    @Autowired
    private JsonMapper objectMapper;

    private String json(Object value) {
        return objectMapper.writeValueAsString(value);
    }

    @Test
    void liming_keepsTheScaleOfEveryNumber() {
        LimingRequirementResponse response = new LimingRequirementResponse(
                new BigDecimal("40.0"), new BigDecimal("70.0"), new BigDecimal("10.00"),
                new BigDecimal("1.18"), new BigDecimal("3.00"),
                new LimeApplicationResponse(new BigDecimal("20"), new BigDecimal("100"),
                        new BigDecimal("1"), new BigDecimal("1")),
                new BigDecimal("3.00"), null, null,
                new CorrectionCostResponse(new BigDecimal("180"), new BigDecimal("20"), new BigDecimal("200.00"),
                        new BigDecimal("250.00"), new BigDecimal("600.00"), null),
                null, null);

        assertThat(json(response))
                .contains("\"costPerHectare\":\"600.00\"")
                .contains("\"effectiveTonCost\":\"250.00\"")
                .contains("\"currentBaseSaturation\":\"40.0\"")
                .contains("\"totalCec\":\"10.00\"")
                .contains("\"referenceDosePerHectareTons\":\"3.00\"")
                .contains("\"dosePerHectareTons\":\"3.00\"")
                .contains("\"incorporationDepthCm\":\"20\"");
    }

    @Test
    void smpLiming_keepsTheScaleOfEveryNumber() {
        SmpLimingResponse response = new SmpLimingResponse(
                new BigDecimal("5.7"), "6,0", new BigDecimal("4.0"), new BigDecimal("80"),
                new BigDecimal("1.25"), new BigDecimal("5.00"), null,
                new BigDecimal("5.00"), new BigDecimal("50.00"), null, null, null,
                new SmpLimingResponse.LowBufferResponse(new BigDecimal("1.5"), new BigDecimal("0.40"),
                        new BigDecimal("1.67"), new BigDecimal("2.08"), new BigDecimal("2.08"), null),
                null, null, null);

        assertThat(json(response))
                .contains("\"smpIndex\":\"5.7\"")
                .contains("\"tabulatedDoseTons\":\"4.0\"")
                .contains("\"dosePerHectareTons\":\"5.00\"")
                .contains("\"totalTons\":\"50.00\"")
                .contains("\"requirementTons\":\"1.67\"")
                .contains("\"aluminumCmolc\":\"0.40\"");
    }

    @Test
    void gypsum_keepsTheScaleOfEveryNumber() {
        GypsumRequirementResponse response = new GypsumRequirementResponse(
                new BigDecimal("1750.00"), new BigDecimal("14000.00"), "RECOMMENDED", "motivo",
                null, null, null, null);

        assertThat(json(response))
                .contains("\"dosePerHectareKg\":\"1750.00\"")
                .contains("\"totalKg\":\"14000.00\"");
    }

    @Test
    void indices_keepTheScaleOfEveryNumber() {
        SoilFertilityIndicesResponse response = new SoilFertilityIndicesResponse(
                new BigDecimal("4.00"), null, new BigDecimal("10.00"), new BigDecimal("40.0"),
                null, null, null, null, null, null, null, null);

        assertThat(json(response))
                .contains("\"sumOfBases\":\"4.00\"")
                .contains("\"baseSaturation\":\"40.0\"");
    }

    @Test
    void cationBalanceIndicator_keepsTheScaleOfValueAndRange() {
        CationBalanceIndicatorResponse response = new CationBalanceIndicatorResponse(
                new BigDecimal("4.0"), "ADEQUATE", "Dentro da faixa adequada",
                new BigDecimal("2"), new BigDecimal("10"), null, null);

        assertThat(json(response))
                .contains("\"value\":\"4.0\"")
                .contains("\"adequateLowerBound\":\"2\"")
                .contains("\"adequateUpperBound\":\"10\"");
    }
}
