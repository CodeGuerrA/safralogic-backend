package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * A dose do sistema tem de ser a NBR 5891 aplicada ao valor EXATO da fórmula do
 * manual, em toda a faixa de uso — não só nos exemplos.
 *
 * O gabarito é independente da implementação: a fórmula original, sem a
 * simplificação algébrica que o código usa, montada como uma única fração de
 * inteiros e arredondada por BigDecimal.divide(..., 2, HALF_EVEN), que arredonda
 * o quociente exato. Qualquer dízima cortada no meio da conta do sistema que
 * desloque um empate aparece aqui como divergência.
 *
 *   NC × SC/100 × PF/20 = T·(V2 − 100·SB/T)/100 · 100/PRNT · SC/100 · PF/20
 *                       = T·(V2·T − 100·SB)·100·SC·PF / (T·100·PRNT·100·20)
 */
class LimingExactRoundingPropertyTest {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWENTY = new BigDecimal("20");

    private final LimingRequirementCalculator baseSaturation = new LimingRequirementCalculator();
    private final SmpLimingCalculator smp = new SmpLimingCalculator();

    @Test
    void saturacaoPorBases_emTodaAGrade_doseIgualANormaSobreOValorExato() {
        List<String> divergences = new ArrayList<>();
        int checked = 0;
        for (int calcium10 = 5; calcium10 <= 80; calcium10 += 5) {
            for (int acidity10 = 10; acidity10 <= 90; acidity10 += 7) {
                for (int target = 40; target <= 80; target += 10) {
                    for (int prnt = 50; prnt <= 150; prnt += 3) {
                        for (int[] application : new int[][] { { 20, 100 }, { 30, 100 }, { 15, 75 }, { 5, 50 } }) {
                            BigDecimal calcium = BigDecimal.valueOf(calcium10, 1);
                            BigDecimal acidity = BigDecimal.valueOf(acidity10, 1);
                            BigDecimal magnesium = new BigDecimal("1.0");
                            BigDecimal potassium = new BigDecimal("0.3");
                            BigDecimal sumOfBases = calcium.add(magnesium).add(potassium);
                            BigDecimal totalCec = sumOfBases.add(acidity);
                            BigDecimal targetV = BigDecimal.valueOf(target);
                            BigDecimal depth = BigDecimal.valueOf(application[0]);
                            BigDecimal surface = BigDecimal.valueOf(application[1]);

                            BigDecimal numerator = totalCec
                                    .multiply(targetV.multiply(totalCec).subtract(HUNDRED.multiply(sumOfBases)))
                                    .multiply(HUNDRED).multiply(surface).multiply(depth);
                            if (numerator.signum() <= 0) {
                                continue;
                            }
                            BigDecimal denominator = totalCec.multiply(HUNDRED).multiply(BigDecimal.valueOf(prnt))
                                    .multiply(HUNDRED).multiply(TWENTY);
                            BigDecimal expected = numerator.divide(denominator, 2, RoundingMode.HALF_EVEN);

                            BigDecimal actual = baseSaturation.calculate(new LimingRequirementDomainRequest(
                                    new SoilSample(calcium, magnesium, potassium, null, null, acidity,
                                            CationUnit.CMOLC_DM3),
                                    targetV, BigDecimal.valueOf(prnt), null,
                                    LimeApplication.of(depth, surface))).dosePerHectareTons();

                            checked++;
                            if (actual.compareTo(expected) != 0) {
                                divergences.add("Ca=" + calcium + " H+Al=" + acidity + " V2=" + target
                                        + " PRNT=" + prnt + " PF=" + depth + " SC=" + surface
                                        + " sistema=" + actual + " norma=" + expected);
                            }
                        }
                    }
                }
            }
        }
        assertThat(checked).isGreaterThan(20_000);
        assertThat(divergences).isEmpty();
    }

    /** Tabela × 100/PRNT × SC/100 × PF/20 = tabela·100·SC·PF / (PRNT·100·20), sobre as 28 linhas. */
    @Test
    void smp_emTodaATabela_doseIgualANormaSobreOValorExato() {
        List<String> divergences = new ArrayList<>();
        int checked = 0;
        for (int index10 = 44; index10 <= 71; index10++) {
            for (TargetPh target : TargetPh.values()) {
                for (int prnt = 50; prnt <= 200; prnt++) {
                    for (int[] application : new int[][] { { 20, 100 }, { 30, 100 }, { 10, 75 } }) {
                        BigDecimal index = BigDecimal.valueOf(index10, 1);
                        BigDecimal depth = BigDecimal.valueOf(application[0]);
                        BigDecimal surface = BigDecimal.valueOf(application[1]);
                        BigDecimal tabulated = smp.calculate(new SmpLimingDomainRequest(
                                index, target, HUNDRED, null)).tabulatedDoseTons();

                        BigDecimal expected = tabulated.multiply(HUNDRED).multiply(surface).multiply(depth)
                                .divide(BigDecimal.valueOf(prnt).multiply(HUNDRED).multiply(TWENTY), 2,
                                        RoundingMode.HALF_EVEN);
                        BigDecimal actual = smp.calculate(new SmpLimingDomainRequest(index, target,
                                BigDecimal.valueOf(prnt), null, LimeApplication.of(depth, surface)))
                                .dosePerHectareTons();

                        checked++;
                        if (actual.compareTo(expected) != 0) {
                            divergences.add("SMP=" + index + " pH=" + target.getLabel() + " PRNT=" + prnt
                                    + " PF=" + depth + " SC=" + surface + " sistema=" + actual
                                    + " norma=" + expected);
                        }
                    }
                }
            }
        }
        assertThat(checked).isGreaterThan(30_000);
        assertThat(divergences).isEmpty();
    }
}
