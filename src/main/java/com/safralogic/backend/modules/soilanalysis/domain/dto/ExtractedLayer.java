package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;

/**
 * Uma profundidade de amostragem do laudo. Os campos declared* são os índices
 * que o próprio laboratório imprime — servem de oráculo para reconferir a
 * leitura, e ficam nulos quando o laudo não os traz.
 */
public record ExtractedLayer(
        /** Identificação da amostra, quando o laudo usa amostras em vez de profundidades. */
        String sampleLabel,
        Integer depthFromCm,
        Integer depthToCm,
        ExtractedValue calcium,
        ExtractedValue magnesium,
        ExtractedValue potassium,
        ExtractedValue sodium,
        ExtractedValue aluminum,
        ExtractedValue potentialAcidity,
        ExtractedClay clay,
        BigDecimal phWater,
        /** Índice SMP: laudo do RS e de SC traz, e é o que indica calcário naquela região. */
        BigDecimal smpIndex,
        BigDecimal organicMatter,
        BigDecimal phosphorus,
        BigDecimal declaredSumOfBases,
        BigDecimal declaredTotalCec,
        BigDecimal declaredBaseSaturation,
        BigDecimal declaredAluminumSaturation,
        /** Extrator do P como o laudo diz; UNKNOWN quando não diz (EXT-07). */
        NutrientExtractor phosphorusMethod,
        /** Extrator do K como o laudo diz; UNKNOWN quando não diz. */
        NutrientExtractor potassiumMethod,
        /** Unidade da matéria orgânica como impressa; o número fica em organicMatter. */
        OrganicMatterUnit organicMatterUnit,
        BigDecimal phCacl2,
        /** S, B, Cu, Fe, Mn e Zn só em mg/dm³ (ppm é o mesmo número); em outra unidade, nulos. */
        BigDecimal sulfur,
        BigDecimal boron,
        BigDecimal copper,
        BigDecimal iron,
        BigDecimal manganese,
        BigDecimal zinc,
        /** Areia e silte como impressos, em % ou g/kg, como a argila. */
        ExtractedClay sand,
        ExtractedClay silt,
        /** Página do laudo em que a linha está, a partir de 1 (EXT-05). */
        Integer pageNumber,
        /** O rótulo da linha como impresso ("0-20 cm", "122913/19"), para achar a linha no PDF. */
        String sourceRowLabel) {
}
