package com.safralogic.backend.modules.soilanalysis.domain.enums;

import java.math.BigDecimal;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer.SoilAnalysisLayerBuilder;

/**
 * Os valores de uma camada que o agrônomo pode corrigir na revisão, já nas
 * unidades canônicas do sistema (cátions e H+Al em cmolc/dm3, argila em %).
 * Profundidade e identificação da amostra não entram: são a chave da linha.
 *
 * Precisão e escala são as das colunas de soil_analysis_layers: um valor com
 * mais casas seria arredondado pelo banco em silêncio, então a revisão recusa.
 */
public enum EditableLayerField {

    CALCIUM("cálcio", 12, 4, SoilAnalysisLayer::getCalcium, SoilAnalysisLayerBuilder::calcium),
    MAGNESIUM("magnésio", 12, 4, SoilAnalysisLayer::getMagnesium, SoilAnalysisLayerBuilder::magnesium),
    POTASSIUM("potássio", 12, 4, SoilAnalysisLayer::getPotassium, SoilAnalysisLayerBuilder::potassium),
    SODIUM("sódio", 12, 4, SoilAnalysisLayer::getSodium, SoilAnalysisLayerBuilder::sodium),
    ALUMINUM("alumínio", 12, 4, SoilAnalysisLayer::getAluminum, SoilAnalysisLayerBuilder::aluminum),
    POTENTIAL_ACIDITY("acidez potencial (H+Al)", 12, 4, SoilAnalysisLayer::getPotentialAcidity,
            SoilAnalysisLayerBuilder::potentialAcidity),
    CLAY_PERCENT("argila", 6, 3, SoilAnalysisLayer::getClayPercent, SoilAnalysisLayerBuilder::clayPercent),
    PH_WATER("pH em água", 4, 2, SoilAnalysisLayer::getPhWater, SoilAnalysisLayerBuilder::phWater),
    SMP_INDEX("índice SMP", 4, 2, SoilAnalysisLayer::getSmpIndex, SoilAnalysisLayerBuilder::smpIndex),
    ORGANIC_MATTER("matéria orgânica", 8, 3, SoilAnalysisLayer::getOrganicMatter,
            SoilAnalysisLayerBuilder::organicMatter),
    PHOSPHORUS("fósforo", 10, 3, SoilAnalysisLayer::getPhosphorus, SoilAnalysisLayerBuilder::phosphorus);

    private final String label;
    private final int precision;
    private final int scale;
    private final Function<SoilAnalysisLayer, BigDecimal> reader;
    private final BiFunction<SoilAnalysisLayerBuilder, BigDecimal, SoilAnalysisLayerBuilder> writer;

    EditableLayerField(String label, int precision, int scale, Function<SoilAnalysisLayer, BigDecimal> reader,
            BiFunction<SoilAnalysisLayerBuilder, BigDecimal, SoilAnalysisLayerBuilder> writer) {
        this.label = label;
        this.precision = precision;
        this.scale = scale;
        this.reader = reader;
        this.writer = writer;
    }

    public String label() {
        return label;
    }

    public int precision() {
        return precision;
    }

    public int scale() {
        return scale;
    }

    public BigDecimal valueIn(SoilAnalysisLayer layer) {
        return reader.apply(layer);
    }

    public SoilAnalysisLayerBuilder write(SoilAnalysisLayerBuilder builder, BigDecimal value) {
        return writer.apply(builder, value);
    }

    /**
     * Recusa o que a coluna não guarda exatamente: negativo, mais casas decimais
     * que a escala ou mais dígitos inteiros que a precisão permite. Zeros à direita
     * não contam ("5.200" é 5,2). Null é válido: o laudo não traz o teor.
     */
    public void requireStorable(BigDecimal value) {
        if (value == null) {
            return;
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException("O valor de " + label + " não pode ser negativo.");
        }
        BigDecimal significant = value.stripTrailingZeros();
        if (significant.scale() > scale) {
            throw new IllegalArgumentException(
                    "Informe " + label + " com no máximo " + scale + " casas decimais.");
        }
        if (significant.precision() - significant.scale() > precision - scale) {
            throw new IllegalArgumentException("O valor de " + label + " é grande demais para um laudo.");
        }
    }
}
