package com.safralogic.backend.modules.soilanalysis.application.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Revisão humana de uma camada do laudo (EXT-08). A posse do talhão é conferida
 * como nos demais cálculos do talhão (FieldModuleFacade): talhão de outro usuário
 * responde "não encontrado", sem revelar que existe. A camada precisa ser do
 * laudo informado. O laudo passa a REVIEWED, com quem revisou e quando.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewSoilAnalysisLayerService {

    private final FindSoilAnalysisService findSoilAnalysisService;
    private final FieldModuleFacade fieldModuleFacade;
    private final SoilAnalysisLayerReviewPort layerPort;
    private final SoilAnalysisSavePort savePort;
    private final LayerReviewer reviewer;

    @Transactional
    public SoilAnalysisLayer execute(Long soilAnalysisId, Long layerId,
            Map<EditableLayerField, BigDecimal> edits, String userId) {
        SoilAnalysis analysis = findSoilAnalysisService.execute(soilAnalysisId);
        fieldModuleFacade.findFieldById(analysis.getFieldId(), userId);

        SoilAnalysisLayer layer = layerPort.findById(layerId)
                .filter(found -> soilAnalysisId.equals(found.getSoilAnalysisId()))
                .orElseThrow(() -> new SoilAnalysisBusinessException(
                        SoilAnalysisErrorCode.SOIL_ANALYSIS_LAYER_NOT_FOUND,
                        "Camada " + layerId + " não pertence à análise " + soilAnalysisId));

        SoilAnalysisLayer reviewed = layerPort.save(reviewedOrRefused(layer, edits));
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
    private SoilAnalysisLayer reviewedOrRefused(SoilAnalysisLayer layer, Map<EditableLayerField, BigDecimal> edits) {
        try {
            return reviewer.review(layer, edits);
        } catch (IllegalArgumentException e) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_REVIEW_VALUE,
                    e.getMessage(), e);
        }
    }
}
