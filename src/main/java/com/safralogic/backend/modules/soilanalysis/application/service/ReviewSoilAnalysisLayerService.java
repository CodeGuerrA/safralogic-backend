package com.safralogic.backend.modules.soilanalysis.application.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReviewer;
import com.safralogic.backend.shared.util.BrazilDateTime;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReadingConverter;
import java.util.EnumMap;
import java.util.HashMap;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Revisão humana de uma camada do laudo (EXT-08). A posse do talhão é conferida
 * pelo SoilAnalysisAccessGuard, como em todo o módulo: talhão de outro usuário
 * responde "não encontrado", sem revelar que existe. A camada precisa ser do
 * laudo informado. O laudo passa a REVIEWED, com quem revisou e quando.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewSoilAnalysisLayerService {

    private final SoilAnalysisAccessGuard guard;
    private final SoilAnalysisLayerReviewPort layerPort;
    private final SoilAnalysisSavePort savePort;
    private final LayerReviewer reviewer;
    private final LayerReadingConverter readingConverter;

    @Transactional
    public SoilAnalysisLayer execute(Long soilAnalysisId, Long layerId,
            Map<EditableLayerField, BigDecimal> edits, Map<EditableLayerField, LayerReadingUnit> units,
            String userId) {
        SoilAnalysis analysis = guard.requireOwnedWritable(soilAnalysisId, userId);

        SoilAnalysisLayer layer = layerPort.findById(layerId)
                .filter(found -> soilAnalysisId.equals(found.getSoilAnalysisId()))
                .orElseThrow(() -> new SoilAnalysisBusinessException(
                        SoilAnalysisErrorCode.SOIL_ANALYSIS_LAYER_NOT_FOUND,
                        "Camada " + layerId + " não pertence à análise " + soilAnalysisId));

        SoilAnalysisLayer reviewed = layerPort.save(reviewedOrRefused(layer, edits, units));
        savePort.save(analysis.toBuilder()
                .extractionStatus(ExtractionStatus.REVIEWED)
                .reviewedBy(userId)
                .reviewedAt(BrazilDateTime.nowDateTime())
                .build());

        log.info("Camada revisada: analiseId={}, camadaId={}, campos={}", soilAnalysisId, layerId,
                reviewed.getEditedFields().keySet());
        return reviewed;
    }

    /** Valor que a coluna não guarda exatamente: 400, com a regra dita pela mensagem do código. */
    private SoilAnalysisLayer reviewedOrRefused(SoilAnalysisLayer layer, Map<EditableLayerField, BigDecimal> edits,
            Map<EditableLayerField, LayerReadingUnit> units) {
        try {
            return reviewInReportUnits(layer, edits, units);
        } catch (IllegalArgumentException e) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_REVIEW_VALUE,
                    e.getMessage(), e);
        }
    }

    /**
     * Valor digitado na unidade do laudo vira canônico pelo mesmo conversor da
     * extração; o número digitado fica como a leitura atual do campo.
     */
    private SoilAnalysisLayer reviewInReportUnits(SoilAnalysisLayer layer, Map<EditableLayerField, BigDecimal> edits,
            Map<EditableLayerField, LayerReadingUnit> units) {
        if (!edits.keySet().containsAll(units.keySet())) {
            throw new IllegalArgumentException("Unidade informada para um campo que não foi enviado.");
        }
        // HashMap: aceita o null que apaga o teor.
        Map<EditableLayerField, BigDecimal> canonical = new HashMap<>();
        Map<EditableLayerField, LayerReading> typed = new EnumMap<>(EditableLayerField.class);
        edits.forEach((field, value) -> {
            LayerReadingUnit unit = units.get(field);
            if (unit == null || value == null) {
                canonical.put(field, value);
                return;
            }
            LayerReading reading = new LayerReading(value, unit);
            canonical.put(field, readingConverter.toCanonical(field, reading));
            typed.put(field, reading);
        });
        return reviewer.review(layer, canonical, typed);
    }
}
