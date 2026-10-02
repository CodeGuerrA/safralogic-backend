package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * A escala do número faz parte da recomendação: a calculadora arredonda a dose
 * para 2 casas pela NBR 5891, e "3.00 t/ha" não pode chegar ao navegador como 3.
 * Número JSON perde a escala no JSON.parse do navegador; texto não. Por isso
 * todo BigDecimal das respostas da calculadora sai como texto.
 *
 * Usa o ObjectMapper da aplicação (@JsonTest).
 */
@JsonTest
class CalculationResponseScaleJsonTest {

    @Autowired
    private ObjectMapper objectMapper;

    private String json(Object value) throws JsonProcessingException {
        return objectMapper.writeValueAsString(value);
    }

    @Test
    void liming_keepsTheScaleOfEveryNumber() throws JsonProcessingException {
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
    void smpLiming_keepsTheScaleOfEveryNumber() throws JsonProcessingException {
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
    void gypsum_keepsTheScaleOfEveryNumber() throws JsonProcessingException {
        GypsumRequirementResponse response = new GypsumRequirementResponse(
                new BigDecimal("1750.00"), new BigDecimal("14000.00"), "RECOMMENDED", "motivo",
                null, null, null, null);

        assertThat(json(response))
                .contains("\"dosePerHectareKg\":\"1750.00\"")
                .contains("\"totalKg\":\"14000.00\"");
    }

    @Test
    void indices_keepTheScaleOfEveryNumber() throws JsonProcessingException {
        SoilFertilityIndicesResponse response = new SoilFertilityIndicesResponse(
                new BigDecimal("4.00"), null, new BigDecimal("10.00"), new BigDecimal("40.0"),
                null, null, null, null, null, null, null, null);

        assertThat(json(response))
                .contains("\"sumOfBases\":\"4.00\"")
                .contains("\"baseSaturation\":\"40.0\"");
    }

    @Test
    void cationBalanceIndicator_keepsTheScaleOfValueAndRange() throws JsonProcessingException {
        CationBalanceIndicatorResponse response = new CationBalanceIndicatorResponse(
                new BigDecimal("4.0"), "ADEQUATE", "Dentro da faixa adequada",
                new BigDecimal("2"), new BigDecimal("10"), null, null);

        assertThat(json(response))
                .contains("\"value\":\"4.0\"")
                .contains("\"adequateLowerBound\":\"2\"")
                .contains("\"adequateUpperBound\":\"10\"");
    }
}
