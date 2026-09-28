package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Índices e balanço de cátions: cada valor exibido tem de ser a NBR 5891 aplicada
 * ao quociente EXATO da fórmula do manual (Embrapa 2017, itens 6.2 a 6.5 e 7.2;
 * ANDA, Boletim Técnico 2). O gabarito divide as frações de uma vez com
 * BigDecimal.divide(..., escala, HALF_EVEN), que arredonda o quociente exato;
 * teores com 2 casas, como nos laudos, geram muitos empates exatos.
 */
class IndicesExactRoundingPropertyTest {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SoilFertilityIndicesCalculator indices = new SoilFertilityIndicesCalculator();
    private final CationBalanceCalculator balance = new CationBalanceCalculator();

    @Test
    void indicesEBalanco_emTodaAGrade_iguaisANormaSobreOValorExato() {
        List<String> divergences = new ArrayList<>();
        int checked = 0;
        for (int ca = 5; ca <= 800; ca += 37) {
            for (int mg = 5; mg <= 300; mg += 29) {
                for (int k = 2; k <= 90; k += 11) {
                    for (int al = 0; al <= 150; al += 25) {
                        for (int hal = 50; hal <= 900; hal += 85) {
                            BigDecimal calcium = BigDecimal.valueOf(ca, 2);
                            BigDecimal magnesium = BigDecimal.valueOf(mg, 2);
                            BigDecimal potassium = BigDecimal.valueOf(k, 2);
                            BigDecimal sodium = BigDecimal.valueOf(k + 3L, 2);
                            BigDecimal aluminum = BigDecimal.valueOf(al, 2);
                            BigDecimal acidity = BigDecimal.valueOf(hal, 2);
                            SoilSample sample = new SoilSample(calcium, magnesium, potassium, sodium, aluminum,
                                    acidity, CationUnit.CMOLC_DM3);

                            BigDecimal s = calcium.add(magnesium).add(potassium).add(sodium);
                            BigDecimal t = s.add(aluminum);
                            BigDecimal bigT = s.add(acidity);

                            SoilFertilityIndices fertility = indices.calculate(sample);
                            CationBalance cations = balance.calculate(sample);

                            check(divergences, "V%", fertility.baseSaturation(), percent(s, bigT));
                            check(divergences, "m%", fertility.aluminumSaturation(), percent(aluminum, t));
                            check(divergences, "PST", fertility.sodiumSaturation(), percent(sodium, bigT));
                            check(divergences, "Ca/Mg", cations.calciumMagnesiumRatio().value(),
                                    calcium.divide(magnesium, 1, RoundingMode.HALF_EVEN));
                            check(divergences, "Ca/K", cations.calciumPotassiumRatio().value(),
                                    calcium.divide(potassium, 1, RoundingMode.HALF_EVEN));
                            check(divergences, "Mg/K", cations.magnesiumPotassiumRatio().value(),
                                    magnesium.divide(potassium, 1, RoundingMode.HALF_EVEN));
                            check(divergences, "Ca%", cations.calciumSaturation().value(), percent(calcium, bigT));
                            check(divergences, "Mg%", cations.magnesiumSaturation().value(),
                                    percent(magnesium, bigT));
                            check(divergences, "K%", cations.potassiumSaturation().value(),
                                    percent(potassium, bigT));
                            checked++;
                        }
                    }
                }
            }
        }
        assertThat(checked).isGreaterThan(50_000);
        assertThat(divergences).isEmpty();
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return part.multiply(HUNDRED).divide(whole, 1, RoundingMode.HALF_EVEN);
    }

    private static void check(List<String> divergences, String index, BigDecimal actual, BigDecimal expected) {
        if (actual.compareTo(expected) != 0 && divergences.size() < 20) {
            divergences.add(index + ": sistema=" + actual + " norma=" + expected);
        }
    }
}
