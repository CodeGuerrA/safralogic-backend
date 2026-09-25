package com.safralogic.backend.modules.soilanalysis.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;
import com.safralogic.backend.modules.soilanalysis.domain.model.DeclaredIndices;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReconciliation;

/**
 * Reconfere os índices que o laudo imprime contra os recalculados a partir
 * dos teores lidos. Serve para pegar erro de leitura (coluna trocada, unidade
 * errada), que erra por ordem de grandeza; divergência não bloqueia a
 * gravação, só marca a camada.
 *
 * As fórmulas vêm do SoilSample, a mesma fonte da calculadora (Manual de
 * Métodos de Análise de Solo, Embrapa, 3. ed., 2017: S = Ca + Mg + Na + K no
 * cap. 6.2.2 e m = 100·Al/(S + Al) no cap. 7.2), e são usadas em precisão
 * plena: comparar valor arredondado contra o arredondado do laudo zeraria a
 * divergência e esconderia a diferença real.
 *
 * SB, T e V% usam tolerância relativa de 5% — critério nosso, não norma: absorve
 * o arredondamento com que o laudo imprime e não deixa passar erro de leitura.
 *
 * O m% não pode usar só a relativa. Com Al pequeno impresso com uma casa, o
 * arredondamento sozinho gera dezenas de % de diferença relativa (laudo real da
 * UNISC: Al 0,1 → m 0,58% contra 0,7% impresso, leitura correta). A tolerância
 * do m% é a maior entre os 5% e o quanto o m% pode variar só pelo arredondamento
 * dos teores impressos, propagado em primeira ordem no pior caso (JCGM 100:2008,
 * GUM, §5; resolução de indicação = ± meia unidade do último dígito, F.2.2.1):
 *
 *   m = 100·Al/(S + Al), t = S + Al
 *   |∂m/∂Al| = 100·S/t²   |∂m/∂S| = 100·Al/t²
 *   limite = 100·(S·δ + Al·n·δ)/t² + δm
 *
 * com δ = 0,05 cmolc/dm3 (teor impresso com uma casa em cmolc, ou inteiro em
 * mmolc), n = número de cátions somados em S e δm = 0,5 ponto percentual (m%
 * impresso inteiro). O manual não fixa casas decimais para o laudo; os dois δ
 * são o pior arredondamento visto nos laudos reais (UNISC imprime Al com uma
 * casa). Laudo com mais casas só ganha folga, e erro de leitura segue ordens
 * de grandeza acima do limite.
 */
public class LayerReconciler {

    private static final BigDecimal RELATIVE_TOLERANCE = new BigDecimal("0.05");
    private static final BigDecimal CONTENT_HALF_RESOLUTION = new BigDecimal("0.05");
    private static final BigDecimal PRINTED_PERCENT_HALF_RESOLUTION = new BigDecimal("0.5");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int CATIONS_WITHOUT_SODIUM = 3;
    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final int VALUE_SCALE = 2;
    private static final int DIVERGENCE_SCALE = 3;

    public LayerReconciliation reconcile(LayerContents contents, DeclaredIndices declared) {
        SoilSample sample = toSample(contents);
        return LayerReconciliation.of(List.of(
                relativeCheck(ReconciledIndex.SUM_OF_BASES,
                        sample == null ? null : sample.sumOfBases(), declared.sumOfBases()),
                relativeCheck(ReconciledIndex.TOTAL_CEC,
                        sample == null ? null : sample.totalCec(), declared.totalCec()),
                relativeCheck(ReconciledIndex.BASE_SATURATION,
                        baseSaturation(sample), declared.baseSaturation()),
                aluminumSaturationCheck(sample, contents, declared.aluminumSaturation())));
    }

    /**
     * O SoilSample exige Ca, Mg, K e H+Al e rejeita teor negativo. Laudo
     * incompleto ou lido com sinal errado não é recalculável: vira NOT_POSSIBLE
     * em vez de derrubar a camada.
     */
    private static SoilSample toSample(LayerContents contents) {
        if (contents.calcium() == null || contents.magnesium() == null
                || contents.potassium() == null || contents.potentialAcidity() == null) {
            return null;
        }
        try {
            return new SoilSample(contents.calcium(), contents.magnesium(), contents.potassium(),
                    contents.sodium(), contents.aluminum(), contents.potentialAcidity(),
                    CationUnit.CMOLC_DM3);
        } catch (AgroCalculationBusinessException e) {
            return null;
        }
    }

    /** V% é indefinido com T zero; o SoilSample lança nesse caso. */
    private static BigDecimal baseSaturation(SoilSample sample) {
        return sample == null || sample.totalCec().signum() == 0 ? null : sample.baseSaturation();
    }

    private static IndexCheck relativeCheck(ReconciledIndex index, BigDecimal calculated,
            BigDecimal declared) {
        if (calculated == null || declared == null || declared.signum() == 0) {
            return IndexCheck.notPossible(index, rounded(calculated), declared);
        }
        BigDecimal ratio = relativeDivergence(calculated, declared);
        ConsistencyStatus status = ratio.compareTo(RELATIVE_TOLERANCE) > 0
                ? ConsistencyStatus.DIVERGENT
                : ConsistencyStatus.OK;
        return new IndexCheck(index, rounded(calculated), declared, asPercent(ratio), status);
    }

    private static IndexCheck aluminumSaturationCheck(SoilSample sample, LayerContents contents,
            BigDecimal declared) {
        BigDecimal calculated = sample == null ? null : sample.aluminumSaturation();
        if (calculated == null || declared == null) {
            return IndexCheck.notPossible(ReconciledIndex.ALUMINUM_SATURATION, rounded(calculated),
                    declared);
        }
        BigDecimal difference = calculated.subtract(declared).abs();
        BigDecimal tolerance = RELATIVE_TOLERANCE.multiply(declared.abs())
                .max(roundingBound(sample, contents));
        ConsistencyStatus status = difference.compareTo(tolerance) > 0
                ? ConsistencyStatus.DIVERGENT
                : ConsistencyStatus.OK;
        BigDecimal divergencePct = declared.signum() == 0
                ? (calculated.signum() == 0 ? BigDecimal.ZERO.setScale(DIVERGENCE_SCALE) : null)
                : asPercent(relativeDivergence(calculated, declared));
        return new IndexCheck(ReconciledIndex.ALUMINUM_SATURATION, rounded(calculated), declared,
                divergencePct, status);
    }

    /** Quanto o m% pode variar, em pontos percentuais, só pelo arredondamento impresso. */
    private static BigDecimal roundingBound(SoilSample sample, LayerContents contents) {
        BigDecimal sumOfBases = sample.sumOfBases();
        BigDecimal aluminum = contents.aluminum();
        BigDecimal effectiveCec = sample.effectiveCec();
        int summedCations = CATIONS_WITHOUT_SODIUM + (contents.sodium() == null ? 0 : 1);

        BigDecimal sensitivityWeightedError = sumOfBases.multiply(CONTENT_HALF_RESOLUTION)
                .add(aluminum.multiply(new BigDecimal(summedCations)).multiply(CONTENT_HALF_RESOLUTION));
        return ONE_HUNDRED.multiply(sensitivityWeightedError)
                .divide(effectiveCec.pow(2), PRECISION)
                .add(PRINTED_PERCENT_HALF_RESOLUTION);
    }

    private static BigDecimal relativeDivergence(BigDecimal calculated, BigDecimal declared) {
        return calculated.subtract(declared).abs().divide(declared.abs(), PRECISION);
    }

    private static BigDecimal asPercent(BigDecimal ratio) {
        return ratio.multiply(ONE_HUNDRED).setScale(DIVERGENCE_SCALE, RoundingMode.HALF_EVEN);
    }

    private static BigDecimal rounded(BigDecimal value) {
        return value == null ? null : value.setScale(VALUE_SCALE, RoundingMode.HALF_EVEN);
    }
}
