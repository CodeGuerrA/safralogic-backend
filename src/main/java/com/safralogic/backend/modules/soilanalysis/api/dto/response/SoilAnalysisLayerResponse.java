package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Uma profundidade de amostragem do laudo, com os teores já normalizados")
public record SoilAnalysisLayerResponse(

        @Schema(description = "ID da camada, usado para revisar os valores", example = "10") Long id,
        @Schema(description = "Ordem da linha no laudo", example = "0") Integer rowIndex,
        @Schema(description = "Identificação da amostra, quando o laudo usa amostras", example = "122913/19") String sampleLabel,
        @Schema(description = "Profundidade inicial, em cm (nulo quando o laudo não informa)", example = "0") Integer depthFromCm,
        @Schema(description = "Profundidade final, em cm", example = "20") Integer depthToCm,
        @Schema(description = "Talhão desta amostra no laudo com várias amostras; ausente se não foi ligada", example = "2") Long fieldId,
        @Schema(description = "A profundidade foi informada ao ligar a amostra, não impressa no laudo") Boolean depthFromLink,
        @Schema(description = "Cálcio trocável, em cmolc/dm³", example = "2.5") BigDecimal calcium,
        @Schema(description = "Magnésio trocável, em cmolc/dm³", example = "1.2") BigDecimal magnesium,
        @Schema(description = "Potássio trocável, em cmolc/dm³", example = "0.2992") BigDecimal potassium,
        @Schema(description = "Sódio trocável, em cmolc/dm³") BigDecimal sodium,
        @Schema(description = "Alumínio trocável, em cmolc/dm³", example = "0.4") BigDecimal aluminum,
        @Schema(description = "Acidez potencial (H+Al), em cmolc/dm³", example = "6.0") BigDecimal potentialAcidity,
        @Schema(description = "Teor de argila, em %", example = "35.0") BigDecimal clayPercent,
        @Schema(description = "pH em água", example = "5.4") BigDecimal phWater,
        @Schema(description = "Índice SMP (laudos do RS e de SC)", example = "5.7") BigDecimal smpIndex,
        @Schema(description = "Matéria orgânica") BigDecimal organicMatter,
        @Schema(description = "Fósforo, em mg/dm³") BigDecimal phosphorus,
        @Schema(description = "Extrator do P: RESIN, MEHLICH_1, MEHLICH_3, BRAY_1, OTHER (outro, dito no laudo) ou UNKNOWN (o laudo não diz)", example = "MEHLICH_1") String phosphorusMethod,
        @Schema(description = "Extrator do K, como o do P", example = "MEHLICH_1") String potassiumMethod,
        @Schema(description = "Unidade da matéria orgânica como impressa: G_DM3, PERCENT, G_KG ou DAG_KG", example = "PERCENT") String organicMatterUnit,
        @Schema(description = "pH em CaCl2", example = "5.1") BigDecimal phCacl2,
        @Schema(description = "Enxofre, em mg/dm³") BigDecimal sulfur,
        @Schema(description = "Boro, em mg/dm³") BigDecimal boron,
        @Schema(description = "Cobre, em mg/dm³") BigDecimal copper,
        @Schema(description = "Ferro, em mg/dm³") BigDecimal iron,
        @Schema(description = "Manganês, em mg/dm³") BigDecimal manganese,
        @Schema(description = "Zinco, em mg/dm³") BigDecimal zinc,
        @Schema(description = "Areia, em %") BigDecimal sandPercent,
        @Schema(description = "Silte, em %") BigDecimal siltPercent,
        @Schema(description = "Página do laudo em que a linha está, a partir de 1", example = "1") Integer pageNumber,
        @Schema(description = "Rótulo da linha como impresso no laudo", example = "0-20 cm") String sourceRowLabel,
        @Schema(description = "Conferência da camada: OK, DIVERGENT, NOT_POSSIBLE ou OUT_OF_RANGE (vale o mais grave)", example = "OK") String consistencyStatus,
        @Schema(description = "Maior divergência relativa entre os índices conferidos, em %") BigDecimal maxDivergencePct,
        @Schema(description = "Conferência por índice (SB, T, V% e m%); ausente nas camadas extraídas antes desta conferência") List<IndexCheckResponse> indexChecks,
        @Schema(description = "Valores fora da faixa plausível; lista vazia quando todos estão na faixa, ausente nas camadas extraídas antes desta conferência") List<OutOfRangeValueResponse> outOfRangeValues,
        @Schema(description = "Campos corrigidos na revisão, com o valor lido originalmente; vazio se nada foi corrigido") List<EditedFieldResponse> editedFields,
        @Schema(description = "Teores como impressos no laudo (número e unidade); vazio nas camadas lidas antes disso") List<LayerReadingResponse> readings,
        @Schema(description = "ID do laudo a que a camada pertence; o sincronizador do app liga a camada ao pai por ele", example = "7") Long analysisId,
        @Schema(description = "Data de criação da camada; ausente em camada antiga", nullable = true) LocalDateTime createdAt,
        @Schema(description = "Data da última alteração; ausente se nunca alterada", nullable = true) LocalDateTime updatedAt
) implements Versioned {}
