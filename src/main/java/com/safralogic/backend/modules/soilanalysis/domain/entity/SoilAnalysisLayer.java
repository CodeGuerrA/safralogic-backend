package com.safralogic.backend.modules.soilanalysis.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Uma profundidade de amostragem, com os teores nas unidades canônicas do
 * sistema: cátions em cmolc/dm3 e argila em %.
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class SoilAnalysisLayer {

    private Long id;
    private Long soilAnalysisId;
    private Integer rowIndex;
    private String sampleLabel;
    private Integer depthFromCm;
    private Integer depthToCm;
    /**
     * Talhão desta amostra, quando o laudo traz várias (EXT-09); nulo nas camadas do
     * próprio talhão do laudo e nas amostras ainda não ligadas.
     */
    private Long fieldId;
    /** A profundidade veio do agrônomo ao ligar a amostra, não do laudo; nulo quando veio do laudo. */
    private Boolean depthFromLink;
    private BigDecimal calcium;
    private BigDecimal magnesium;
    private BigDecimal potassium;
    private BigDecimal sodium;
    private BigDecimal aluminum;
    private BigDecimal potentialAcidity;
    private BigDecimal clayPercent;
    private BigDecimal phWater;
    private BigDecimal smpIndex;
    private BigDecimal organicMatter;
    private BigDecimal phosphorus;
    // EXT-07: o que o laudo traz além dos teores de troca.
    private NutrientExtractor phosphorusMethod;
    private NutrientExtractor potassiumMethod;
    private OrganicMatterUnit organicMatterUnit;
    private BigDecimal phCacl2;
    private BigDecimal sulfur;
    private BigDecimal boron;
    private BigDecimal copper;
    private BigDecimal iron;
    private BigDecimal manganese;
    private BigDecimal zinc;
    private BigDecimal sandPercent;
    private BigDecimal siltPercent;
    // EXT-05: de onde, no PDF, veio a linha.
    private Integer pageNumber;
    private String sourceRowLabel;
    private ConsistencyStatus consistencyStatus;
    private BigDecimal maxDivergencePct;
    private List<IndexCheck> indexChecks;
    private List<OutOfRangeValue> outOfRangeValues;
    /**
     * Campos corrigidos na revisão, com o valor que a leitura tinha gravado (null
     * quando o laudo não trazia). Vazio enquanto ninguém corrigiu nada.
     */
    @Builder.Default
    private Map<EditableLayerField, BigDecimal> editedFields = Map.of();
    /**
     * Valor atual de cada teor como o laudo imprime (número e unidade), para a
     * revisão mostrar sem reconverter. Vazio nas camadas lidas antes disso.
     */
    @Builder.Default
    private Map<EditableLayerField, LayerReading> readings = Map.of();
    /** A leitura da IA de cada campo corrigido, na unidade do laudo ("Lido: 150 mmolc/dm³"). */
    @Builder.Default
    private Map<EditableLayerField, LayerReading> originalReadings = Map.of();
    /** Datas de gravação, preenchidas pela persistência; nulas em camada antiga ainda sem preenchimento. */
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** A camada é a de {@code fromCm} a {@code toCm} (ex.: 0-20 e 20-40, as que a calagem e o gesso usam). */
    public boolean isDepth(int fromCm, int toCm) {
        return Integer.valueOf(fromCm).equals(depthFromCm) && Integer.valueOf(toCm).equals(depthToCm);
    }
}
