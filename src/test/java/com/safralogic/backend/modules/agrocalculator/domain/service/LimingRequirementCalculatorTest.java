package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Método da saturação por bases: NC (t/ha) = T x (V2 - V1)/100 x f, com
 * f = 100/PRNT. Fonte: SOUSA & LOBATO, Correção do Solo e Adubação da Cultura
 * da Soja, Circular Técnica 33, Embrapa-CPAC, 1996.
 *
 * A amostra base tem SB = 4,0 e H+Al = 6,0, logo T = 10,0 cmolc/dm3 e V1 = 40%.
 */
class LimingRequirementCalculatorTest {

    private final LimingRequirementCalculator calculator = new LimingRequirementCalculator();

    private static SoilSample sampleWithFortyPercentBaseSaturation() {
        return new SoilSample(
                new BigDecimal("2.5"), new BigDecimal("1.2"), new BigDecimal("0.3"),
                null, new BigDecimal("0.4"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3);
    }

    private static LimingRequirementDomainRequest request(String target, String prnt, String area) {
        return new LimingRequirementDomainRequest(
                sampleWithFortyPercentBaseSaturation(),
                new BigDecimal(target),
                new BigDecimal(prnt),
                area == null ? null : new BigDecimal(area));
    }

    @Test
    void calculate_prntOfOneHundred_retornaDoseSemFatorDeCorrecao() {
        LimingRequirement result = calculator.calculate(request("70", "100", null));

        assertThat(result.currentBaseSaturation()).isEqualByComparingTo("40.0");
        assertThat(result.totalCec()).isEqualByComparingTo("10.00");
        assertThat(result.correctionFactor()).isEqualByComparingTo("1.00");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("3.00");
    }

    @Test
    void calculate_prntBelowOneHundred_aumentaDosePeloFatorDeCorrecao() {
        LimingRequirement result = calculator.calculate(request("70", "85", null));

        assertThat(result.correctionFactor()).isEqualByComparingTo("1.18");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("3.53");
    }

    /** V2 = 50% é o alvo usual no Cerrado (Circular Técnica 33). */
    @Test
    void calculate_cerradoTarget_retornaDoseMenor() {
        assertThat(calculator.calculate(request("50", "100", null)).dosePerHectareTons())
                .isEqualByComparingTo("1.00");
    }

    @Test
    void calculate_currentAboveTarget_retornaDoseZero() {
        LimingRequirement result = calculator.calculate(request("35", "100", null));

        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("0.00");
        assertThat(result.totalTons()).isNull();
    }

    @Test
    void calculate_areaInformed_retornaTotalDaArea() {
        LimingRequirement result = calculator.calculate(request("70", "100", "12.5"));

        assertThat(result.totalTons()).isEqualByComparingTo("37.50");
    }

    @Test
    void calculate_areaNotInformed_retornaTotalNulo() {
        assertThat(calculator.calculate(request("70", "100", null)).totalTons()).isNull();
    }

    @Test
    void calculate_zeroPrnt_lancaBusinessException() {
        assertThatThrownBy(() -> calculator.calculate(request("70", "0", null)))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE);
    }

    @Test
    void calculate_targetBaseSaturationAboveOneHundred_lancaForaDaFaixa() {
        assertThatThrownBy(() -> calculator.calculate(request("100.5", "100", null)))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE);
    }

    @Test
    void calculate_targetBaseSaturationBelowZero_lancaForaDaFaixa() {
        assertThatThrownBy(() -> calculator.calculate(request("-1", "100", null)))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE);
    }

    @Test
    void calculate_targetBaseSaturationOfOneHundred_estaNaFaixa() {
        assertThat(calculator.calculate(request("100", "100", null)).dosePerHectareTons()).isEqualByComparingTo("6.00");
    }

    private static LimingRequirementDomainRequest withApplication(String target, String prnt,
            String depth, String surface, String area) {
        return new LimingRequirementDomainRequest(
                sampleWithFortyPercentBaseSaturation(), new BigDecimal(target), new BigDecimal(prnt),
                area == null ? null : new BigDecimal(area),
                LimeApplication.of(new BigDecimal(depth), new BigDecimal(surface)));
    }

    /*
     * Exemplo resolvido da 5ª Aproximação (CFSEMG 1999, cap. 8): NC 3 t/ha (PRNT 100),
     * área total, camada de 30 cm, PRNT 80 → QC = 3 × 100/100 × 30/20 × 100/80 = 5,625.
     * Com T = 10 e V1 = 40, V2 = 70 dá exatamente NC 3 t/ha a PRNT 100.
     */
    @Test
    void calculate_exemploDaQuintaAproximacao_trintaCmPrnt80() {
        LimingRequirement result = calculator.calculate(withApplication("70", "80", "30", "100", null));

        assertThat(result.referenceDosePerHectareTons()).isEqualByComparingTo("3.75");
        assertThat(result.application().depthFactor()).isEqualByComparingTo("1.5");
        // 5,625 → 5,62 pela NBR 5891 (5 seguido de zeros vai para o par).
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("5.62");
    }

    /*
     * Café formado da 5ª Aproximação: NC 4 t/ha, faixa de 75 %, 5 cm, PRNT 85 →
     * 4 × 0,75 × 5/20 × 100/85 = 0,88235… → 0,88. Fontes secundárias imprimem 0,885
     * porque arredondam 100/85 para 1,18 antes de multiplicar.
     */
    @Test
    void calculate_exemploDoCafeEmFaixa_precisaoPlenaAteOFim() {
        LimingRequirement result = calculator.calculate(withApplication("80", "85", "5", "75", "2"));

        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("0.88");
        // O total parte da dose aplicada já arredondada, que é a que se compra.
        assertThat(result.totalTons()).isEqualByComparingTo("1.76");
    }

    /*
     * A fita de cálculo: cada passo com a fórmula, os números do laudo substituídos
     * e a fonte. Os intermediários levam até 4 casas para a conta à mão fechar com
     * o resultado; só o resultado de cada passo segue a NBR 5891.
     */
    @Test
    void calculate_passoAPassoDaQuintaAproximacao_fechaAContaAMao() {
        LimingRequirement result = calculator.calculate(withApplication("70", "80", "30", "100", "10"));

        assertThat(result.steps()).extracting(CalculationStep::label).containsExactly(
                "CTC a pH 7,0 (T)", "Saturação por bases atual (V1)", "Fator do PRNT (f)",
                "Necessidade de calagem (NC)", "Quantidade a aplicar (QC)", "Total para a área");
        assertThat(result.steps()).extracting(CalculationStep::substitution).containsExactly(
                "4 + 6 = 10,00",
                "100 × 4 / 10 = 40,0",
                "100 / 80 = 1,25",
                "10 × (70 − 40) / 100 × 1,25 = 3,75",
                "3,75 × 100/100 × 30/20 = 5,625 → 5,62",
                "5,62 × 10 = 56,20");
        assertThat(result.steps().get(3).reference()).isEqualTo("Circular Técnica 33 (Embrapa Cerrados)");
        assertThat(result.steps().get(4).reference()).isEqualTo("Embrapa (2021), cap. 9; 5ª Aproximação (1999)");
        assertThat(result.steps().get(4).result()).isEqualByComparingTo("5.62");
        assertThat(result.steps().get(4).unit()).isEqualTo("t/ha");
    }

    /* PRNT 85: a fita mostra o exato (3,5294…) e a seta para o 3,53 do visor. */
    @Test
    void calculate_passoAPasso_fatorComQuatroCasasBateComADose() {
        LimingRequirement result = calculator.calculate(request("70", "85", null));

        assertThat(result.steps()).extracting(CalculationStep::substitution).containsExactly(
                "4 + 6 = 10,00",
                "100 × 4 / 10 = 40,0",
                "100 / 85 = 1,1765",
                "10 × (70 − 40) / 100 × 1,1765 = 3,5294 → 3,53");
    }

    @Test
    void calculate_passoAPasso_saturacaoJaNoAlvo_explicaADoseZero() {
        LimingRequirement result = calculator.calculate(request("35", "100", null));

        CalculationStep nc = result.steps().get(3);
        assertThat(nc.substitution()).isEqualTo("V1 (40) já alcança V2 (35): sem calagem");
        assertThat(nc.result()).isEqualByComparingTo("0");
    }

    /*
     * Empate exato e NBR 5891. NC = T × (V2 − V1)/100 × 100/PRNT é algebricamente
     * (T × V2 − 100 × SB)/PRNT. Com SB 2,8 e H+Al 3,4 (T 6,2), V2 50 e PRNT 80:
     * (6,2 × 50 − 280)/80 = 30/80 = 0,375 → 0,38 (7 é ímpar, vai para o par 8).
     * Pela conta com V1 = 45,1612903… cortado em 16 dígitos dava 0,37.
     */
    @Test
    void calculate_empateExatoNaSegundaCasa_arredondaPelaNormaNaoPelaDizima() {
        SoilSample sample = new SoilSample(new BigDecimal("1.5"), new BigDecimal("1.0"),
                new BigDecimal("0.3"), null, null, new BigDecimal("3.4"), CationUnit.CMOLC_DM3);

        LimingRequirement result = calculator.calculate(new LimingRequirementDomainRequest(
                sample, new BigDecimal("50"), new BigDecimal("80"), null));

        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("0.38");
    }

    /* (10 × 55 − 400) × 75 × 30 / (54 × 2000) = 3,125 → 3,12; a conta em cadeia dava 3,13. */
    @Test
    void calculate_empateExatoNoAjuste_arredondaPelaNorma() {
        assertThat(calculator.calculate(withApplication("55", "54", "30", "75", null)).dosePerHectareTons())
                .isEqualByComparingTo("3.12");
    }

    @Test
    void calculate_semAplicacaoInformada_doseIgualAReferencia() {
        LimingRequirement result = calculator.calculate(request("70", "85", null));

        assertThat(result.referenceDosePerHectareTons()).isEqualByComparingTo("3.53");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("3.53");
        assertThat(result.application().incorporationDepthCm()).isEqualByComparingTo("20");
    }

    @Test
    void calculate_saturacaoAcimaDoAlvo_zeroMesmoComAjuste() {
        LimingRequirement result = calculator.calculate(withApplication("35", "80", "30", "100", null));

        assertThat(result.referenceDosePerHectareTons()).isEqualByComparingTo("0");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("0");
    }

    @Test
    void calculate_missingTargetBaseSaturation_lancaBusinessException() {
        LimingRequirementDomainRequest withoutTarget = new LimingRequirementDomainRequest(
                sampleWithFortyPercentBaseSaturation(), null, new BigDecimal("100"), null);

        assertThatThrownBy(() -> calculator.calculate(withoutTarget))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE);
    }

    /*
     * Exemplo resolvido da 5ª Aproximação (CFSEMG 1999, cap. 8, p. 51), cafeeiro
     * (Ve 60 do Quadro 8.1): SB 0,21, T 8,01, V 2,6 → NC = 8,01 (60 − 2,6)/100 = 4,6 t/ha.
     */
    @Test
    void quintaAproximacao_exemploDoCafeeiro_batecomOManual() {
        SoilSample sample = new SoilSample(new BigDecimal("0.1"), new BigDecimal("0.1"), new BigDecimal("0.01"),
                null, new BigDecimal("0.8"), new BigDecimal("7.8"), CationUnit.CMOLC_DM3);

        LimingRequirement result = calculator.calculate(new LimingRequirementDomainRequest(
                sample, new BigDecimal("60"), new BigDecimal("100"), null));

        // T × V2 − 100 × SB = 480,6 − 21 = 459,6 → 4,596 → 4,60
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("4.60");
    }
}
