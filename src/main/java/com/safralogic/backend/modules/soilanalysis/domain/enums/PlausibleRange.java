package com.safralogic.backend.modules.soilanalysis.domain.enums;

import java.math.BigDecimal;

import com.safralogic.backend.shared.util.ExchangeablePotassium;

import lombok.Getter;

/**
 * Faixa plausível de cada atributo do laudo, na unidade canônica do sistema
 * (cátions e H+Al em cmolc/dm3, argila em %, MO em g/dm3, saturações em %).
 *
 * Serve para pegar erro grosseiro de leitura — unidade trocada (mg/dm3 lido
 * como cmolc/dm3 multiplica o K por 391), vírgula perdida (pH 5,4 vira 54),
 * coluna vizinha — e não para classificar fertilidade. Por isso o limite fica
 * além dos maiores valores publicados de solos brasileiros reais, e não no
 * "típico": valor fora da faixa é atípico e merece conferência, não é erro
 * garantido. Organossolos, solos calcários e sódicos podem passar de alguns
 * limites; quem decide é o agrônomo.
 *
 * Fontes dos limites:
 * - pH: Soil Survey Manual (USDA, 2017), classes de reação — "ultra acid" abaixo
 *   de 3,5 e "very strongly alkaline" acima de 9,0; a faixa 3,0–10,0 cobre as
 *   duas pontas.
 * - SMP: a solução tampão tem pH 7,5 (Manual de Calagem e Adubação RS/SC,
 *   11. ed., 2016, cap. 5); a suspensão com solo não passa dele. Piso igual ao
 *   do pH.
 * - Ca 40: Organossolos com até 32,7 cmolc/dm3 (Galvão e Vahl, 1996, citados
 *   por Ebeling et al., RBCS, 2011); Chernossolo calcário da Chapada do Apodi
 *   com 17,3.
 * - Mg 20: máximos de 9,2 (Organossolos, Ebeling et al., 2011) e 8,5 (Várzeas
 *   de Sousa, RBCS). Os 62,6 de Galvão e Vahl (1996) ficam como atípicos.
 * - K 3: critério do card; maiores publicados 1,3 (Organossolos) e 0,95 (Sousa).
 * - Na 20: solo sódico das Várzeas de Sousa (PB) com 15,8 cmolc/kg e PST 75.
 * - Al 15: solos com argila de atividade alta do Acre, até 13,7 cmolc/kg no B.
 * - H+Al 30: critério do card; Organossolos chegam a 57,5 e ficam marcados
 *   como atípicos, de propósito.
 * - Argila 0–100: é uma porcentagem.
 * - Areia + silte + argila 98–102 (EXT-07): as três frações são a textura inteira e
 *   somam 100 %; a folga de 2 pontos cobre o arredondamento de cada uma no laudo.
 * - MO 138: acima de 80 g/kg de C orgânico o SiBCS (Embrapa, 5. ed., 2018) chama
 *   de material orgânico; 80 × 1,724 (fator de van Bemmelen) ≈ 138.
 * - V% e m% 0–100: são porcentagens da CTC.
 *
 * A ordem das constantes é a ordem em que os avisos aparecem para o agrônomo.
 */
@Getter
public enum PlausibleRange {

    PH_WATER("3.0", "10.0"),
    SMP_INDEX("3.0", "7.5"),
    CALCIUM("0", "40"),
    MAGNESIUM("0", "20"),
    POTASSIUM("0", ExchangeablePotassium.MAX_PLAUSIBLE_CMOLC.toPlainString()),
    SODIUM("0", "20"),
    ALUMINUM("0", "15"),
    POTENTIAL_ACIDITY("0", "30"),
    CLAY("0", "100"),
    TEXTURE_SUM("98", "102"),
    ORGANIC_MATTER("0", "138"),
    BASE_SATURATION("0", "100"),
    ALUMINUM_SATURATION("0", "100");

    private final BigDecimal minimum;
    private final BigDecimal maximum;

    PlausibleRange(String minimum, String maximum) {
        this.minimum = new BigDecimal(minimum);
        this.maximum = new BigDecimal(maximum);
    }

    /** Limites inclusivos: o próprio limite ainda é plausível. */
    public boolean contains(BigDecimal value) {
        return value.compareTo(minimum) >= 0 && value.compareTo(maximum) <= 0;
    }

    public boolean isAboveMaximum(BigDecimal value) {
        return value.compareTo(maximum) > 0;
    }
}
