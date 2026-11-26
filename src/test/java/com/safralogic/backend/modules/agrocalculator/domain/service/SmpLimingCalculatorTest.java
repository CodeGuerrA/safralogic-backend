package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

/**
 * Método oficial do RS e de SC: a dose vem da Tabela 5.2 do Manual de Calagem
 * e Adubação para os Estados do RS e de SC (CQFS-RS/SC, 11. ed., 2016) — mesmos
 * valores da Tabela 6.2 da 10. ed. (2004) —, indexada pelo índice SMP e pelo pH
 * em água desejado. Os valores tabelados são para PRNT 100%.
 */
class SmpLimingCalculatorTest {

    private final SmpLimingCalculator calculator = new SmpLimingCalculator();

    private static SmpLimingDomainRequest request(String smp, TargetPh alvo, String prnt) {
        return new SmpLimingDomainRequest(new BigDecimal(smp), alvo, new BigDecimal(prnt), null);
    }

    @Test
    void calculate_smp57TargetPh60_usaOValorDaTabela() {
        // Tabela 6.2: SMP 5,7 · pH 6,0 -> 4,8 t/ha (PRNT 100%)
        SmpLiming r = calculator.calculate(request("5.7", TargetPh.PH_6_0, "100"));

        assertThat(r.dosePerHectareTons()).isEqualByComparingTo(new BigDecimal("4.8"));
    }

    @Test
    void calculate_smp57TargetPh55_usaAColunaCerta() {
        // mesma linha, coluna do pH 5,5 -> 2,8 t/ha
        assertThat(calculator.calculate(request("5.7", TargetPh.PH_5_5, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("2.8"));
    }

    @Test
    void calculate_prntAbaixoDe100_corrigeADose() {
        // 4,8 t/ha a PRNT 100 -> 4,8 x 100/75 = 6,4 t/ha
        assertThat(calculator.calculate(request("5.7", TargetPh.PH_6_0, "75")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("6.40"));
    }

    @Test
    void calculate_smpMuitoAcido_usaOTetoDaTabela() {
        // SMP 4,4 é o primeiro valor tabelado: 21,0 t/ha para pH 6,0
        assertThat(calculator.calculate(request("4.4", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("21.0"));
    }

    @Test
    void calculate_smpEntreLinhas_arredondaParaADecimaMaisProxima() {
        // 5,74 cai na linha 5,7
        assertThat(calculator.calculate(request("5.74", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("4.8"));
    }

    @Test
    void calculate_smpAcimaDaTabela_doseZero() {
        // A última linha do manual (7,1) já é zero nas três colunas
        assertThat(calculator.calculate(request("7.2", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    /* A primeira linha do manual é "≤ 4,4": vale para todo SMP até 4,4, não é um erro. */
    @Test
    void calculate_smpAbaixoDe44_usaALinhaMenorOuIgualA44() {
        assertThat(calculator.calculate(request("4.0", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("21.0"));
        assertThat(calculator.calculate(request("4.1", TargetPh.PH_6_5, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("29.0"));
    }

    /* SMP 7,0 ainda pede 0,2 t/ha para pH 6,5; o código parava em 6,9 e devolvia zero. */
    @Test
    void calculate_smp70TargetPh65_devolveADoseDaUltimaLinhaComCalcario() {
        assertThat(calculator.calculate(request("7.0", TargetPh.PH_6_5, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("0.2"));
    }

    /*
     * Oráculo: as 28 linhas da Tabela 5.2 extraídas do PDF oficial da 11. ed.
     * (sbcs-nrs.org.br, p. 70) por pdftotext, não digitadas a partir do código.
     */
    @ParameterizedTest(name = "SMP {0}")
    @CsvSource({
            "4.4, 15.0, 21.0, 29.0",
            "4.5, 12.5, 17.3, 24.0",
            "4.6, 10.9, 15.1, 20.0",
            "4.7, 9.6, 13.3, 17.5",
            "4.8, 8.5, 11.9, 15.7",
            "4.9, 7.7, 10.7, 14.2",
            "5.0, 6.6, 9.9, 13.3",
            "5.1, 6.0, 9.1, 12.3",
            "5.2, 5.3, 8.3, 11.3",
            "5.3, 4.8, 7.5, 10.4",
            "5.4, 4.2, 6.8, 9.5",
            "5.5, 3.7, 6.1, 8.6",
            "5.6, 3.2, 5.4, 7.8",
            "5.7, 2.8, 4.8, 7.0",
            "5.8, 2.3, 4.2, 6.3",
            "5.9, 2.0, 3.7, 5.6",
            "6.0, 1.6, 3.2, 4.9",
            "6.1, 1.3, 2.7, 4.3",
            "6.2, 1.0, 2.2, 3.7",
            "6.3, 0.8, 1.8, 3.1",
            "6.4, 0.6, 1.4, 2.6",
            "6.5, 0.4, 1.1, 2.1",
            "6.6, 0.2, 0.8, 1.6",
            "6.7, 0, 0.5, 1.2",
            "6.8, 0, 0.3, 0.8",
            "6.9, 0, 0.2, 0.5",
            "7.0, 0, 0, 0.2",
            "7.1, 0, 0, 0",
    })
    void calculate_everyRowOfTheManual_devolveADoseTabelada(String smp, String ph55, String ph60,
            String ph65) {
        assertThat(calculator.calculate(request(smp, TargetPh.PH_5_5, "100")).tabulatedDoseTons())
                .isEqualByComparingTo(ph55);
        assertThat(calculator.calculate(request(smp, TargetPh.PH_6_0, "100")).tabulatedDoseTons())
                .isEqualByComparingTo(ph60);
        assertThat(calculator.calculate(request(smp, TargetPh.PH_6_5, "100")).tabulatedDoseTons())
                .isEqualByComparingTo(ph65);
    }

    /*
     * Manual 2016, p. 71: em solos pouco tamponados (arenosos ou pobres em MO,
     * "geralmente com índice SMP maior que 6,3") o SMP pode subestimar a dose.
     * A dose tabelada continua saindo, com o aviso.
     */
    @Test
    void calculate_smpAbove63_avisaQueADosePodeSerInsuficiente() {
        SmpLiming r = calculator.calculate(request("6.5", TargetPh.PH_6_0, "100"));

        assertThat(r.dosePerHectareTons()).isEqualByComparingTo("1.1");
        assertThat(r.lowBufferWarning()).contains("6,3").containsIgnoringCase("matéria orgânica");
    }

    @Test
    void calculate_smpAt63OrBelow_semAvisoDeTamponamento() {
        assertThat(calculator.calculate(request("6.3", TargetPh.PH_6_0, "100")).lowBufferWarning()).isNull();
        assertThat(calculator.calculate(request("5.7", TargetPh.PH_6_0, "100")).lowBufferWarning()).isNull();
    }

    @Test
    void calculate_prntZero_lanca() {
        assertThatThrownBy(() -> calculator.calculate(request("5.7", TargetPh.PH_6_0, "0")))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void calculate_comArea_multiplicaOTotal() {
        SmpLiming r = calculator.calculate(new SmpLimingDomainRequest(
                new BigDecimal("5.7"), TargetPh.PH_6_0, new BigDecimal("100"), new BigDecimal("30")));

        assertThat(r.totalTons()).isEqualByComparingTo(new BigDecimal("144.0"));
    }

    /*
     * 6,3 t/ha × 100/138 = 4,5652… → 4,57. Arredondar o fator para 1,4493 antes de
     * multiplicar dava 4,56: a conta corre em precisão plena (AgronomicRounding).
     */
    @Test
    void calculate_prntCalcinado_naoArredondaOFatorAntesDaConta() {
        assertThat(calculator.calculate(request("5.8", TargetPh.PH_6_5, "138")).dosePerHectareTons())
                .isEqualByComparingTo("4.57");
    }

    /*
     * Tabela 5.2, SMP 5,6 e pH 6,0 → 5,4 t/ha. Com PRNT 96: 5,4 × 100/96 = 5,625
     * exato → 5,62 pela NBR 5891; multiplicar pelo fator 1,041666… cortado dava 5,63.
     */
    @Test
    void calculate_empateExatoComFatorPeriodico_arredondaPelaNorma() {
        assertThat(calculator.calculate(request("5.6", TargetPh.PH_6_0, "96")).dosePerHectareTons())
                .isEqualByComparingTo("5.62");
    }

    private static SmpLimingDomainRequest withApplication(String depth, String surface) {
        return new SmpLimingDomainRequest(new BigDecimal("5.7"), TargetPh.PH_6_0, new BigDecimal("100"),
                new BigDecimal("10"), LimeApplication.of(
                        depth == null ? null : new BigDecimal(depth),
                        surface == null ? null : new BigDecimal(surface)));
    }

    /* Manual RS/SC 2016, cap. 3: 0-30 cm recebe 1,5 × a dose de 0-20 cm → 4,8 × 1,5 = 7,2. */
    @Test
    void calculate_incorporacaoA30Cm_devolveReferenciaEDoseAjustada() {
        SmpLiming r = calculator.calculate(withApplication("30", null));

        assertThat(r.referenceDosePerHectareTons()).isEqualByComparingTo("4.80");
        assertThat(r.dosePerHectareTons()).isEqualByComparingTo("7.20");
        assertThat(r.application().depthFactor()).isEqualByComparingTo("1.5");
        assertThat(r.totalTons()).isEqualByComparingTo("72.00");
        assertThat(r.noTillWarning()).isNull();
    }

    /*
     * No plantio direto consolidado a Tabela 5.3 manda ¼ da dose para pH 6,0 em
     * superfície (até 5 t/ha, PRNT 100%), não a proporção da profundidade. Quem
     * reduz a profundidade no SMP é avisado da regra do manual.
     */
    @Test
    void calculate_profundidadeMenorQue20_avisaARegraDoPlantioDireto() {
        SmpLiming r = calculator.calculate(withApplication("10", null));

        assertThat(r.dosePerHectareTons()).isEqualByComparingTo("2.40");
        assertThat(r.noTillWarning()).contains("Tabela 5.3").contains("¼");
    }

    /*
     * Fita do SMP: a linha da Tabela 5.2 que foi usada (5,74 cai na 5,7), o fator do
     * PRNT com 4 casas e a dose. 4,8 × 1,3333 = 6,39984 → 6,40, igual ao exato 6,4.
     */
    @Test
    void calculate_passoAPasso_mostraALinhaDaTabelaUsada() {
        SmpLiming r = calculator.calculate(new SmpLimingDomainRequest(new BigDecimal("5.74"),
                TargetPh.PH_6_0, new BigDecimal("75"), new BigDecimal("10"),
                LimeApplication.of(new BigDecimal("30"), null)));

        assertThat(r.steps()).extracting(CalculationStep::label).containsExactly(
                "Dose da Tabela 5.2", "Fator do PRNT (f)", "Dose para o PRNT informado",
                "Quantidade a aplicar (QC)", "Total para a área");
        assertThat(r.steps()).extracting(CalculationStep::substitution).containsExactly(
                "SMP 5,74 lido como 5,7 (arredondado à décima, ABNT NBR 5891) → linha 5,7; pH em água 6,0 → 4,8",
                "100 / 75 = 1,3333",
                "4,8 × 1,3333 = 6,40",
                "6,4 × 100/100 × 30/20 = 9,60",
                "9,60 × 10 = 96,00");
        assertThat(r.steps().get(0).reference()).isEqualTo("Tabela 5.2 (Manual RS/SC, 2016)");
        assertThat(r.steps().get(0).unit()).isEqualTo("t/ha (PRNT 100%)");
    }

    @Test
    void calculate_passoAPasso_smpAbaixoDe44_citaALinhaMenorOuIgual() {
        assertThat(calculator.calculate(request("4.0", TargetPh.PH_6_0, "100")).steps().get(0).substitution())
                .isEqualTo("SMP 4,0 → linha ≤ 4,4; pH em água 6,0 → 21,0");
    }

    @Test
    void calculate_passoAPasso_smpAcimaDaTabela_explicaADoseZero() {
        assertThat(calculator.calculate(request("7.2", TargetPh.PH_6_0, "100")).steps().get(0).substitution())
                .isEqualTo("SMP 7,2 acima da última linha (7,1): sem calcário");
    }

    @Test
    void calculate_semAplicacaoInformada_usaZeroAVinteEmAreaTotal() {
        SmpLiming r = calculator.calculate(request("5.7", TargetPh.PH_6_0, "100"));

        assertThat(r.referenceDosePerHectareTons()).isEqualByComparingTo(r.dosePerHectareTons());
        assertThat(r.application().incorporationDepthCm()).isEqualByComparingTo("20");
        assertThat(r.application().coveredSurfacePercent()).isEqualByComparingTo("100");
    }

    @Test
    void calculate_smp545_stepShowsThatTheIndexWasRoundedToTheTenth() {
        SmpLiming r = calculator.calculate(request("5.45", TargetPh.PH_6_0, "100"));

        // NBR 5891 (HALF_EVEN): 5,45 vira 5,4; linha 5,4, pH 6,0 -> 6,8 t/ha
        assertThat(r.dosePerHectareTons()).isEqualByComparingTo("6.8");
        assertThat(r.steps().get(0).substitution())
                .contains("SMP 5,45 lido como 5,4").contains("ABNT NBR 5891").contains("linha 5,4");
    }

    @Test
    void calculate_smpAlreadyInTenths_stepDoesNotMentionRounding() {
        SmpLiming r = calculator.calculate(request("5.7", TargetPh.PH_6_0, "100"));

        assertThat(r.steps().get(0).substitution()).doesNotContain("lido como").doesNotContain("NBR");
    }
}
