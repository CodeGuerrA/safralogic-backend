package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.facade.LayerWithReport;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;

import lombok.RequiredArgsConstructor;

/**
 * Uma camada do laudo pelo id, com o laudo dela: é a origem dos teores de um cálculo
 * gravado (CALC-11). A posse é a do laudo, conferida pelo guard antes de devolver.
 */
@Service
@RequiredArgsConstructor
public class FindSoilAnalysisLayerService {

    private final SoilAnalysisLayerReviewPort layerPort;
    private final SoilAnalysisAccessGuard guard;

    public LayerWithReport execute(Long layerId, String userId) {
        SoilAnalysisLayer layer = layerPort.findById(layerId)
                .orElseThrow(() -> new SoilAnalysisBusinessException(
                        SoilAnalysisErrorCode.SOIL_ANALYSIS_LAYER_NOT_FOUND,
                        "Camada " + layerId + " não encontrada"));
        return new LayerWithReport(layer, guard.requireOwned(layer.getSoilAnalysisId(), userId));
    }

    /** A camada tem de ser do laudo pedido: camada de outro laudo responde como não encontrada. */
    public LayerWithReport execute(Long soilAnalysisId, Long layerId, String userId) {
        LayerWithReport found = execute(layerId, userId);
        if (!soilAnalysisId.equals(found.layer().getSoilAnalysisId())) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_LAYER_NOT_FOUND,
                    "Camada " + layerId + " não é do laudo " + soilAnalysisId);
        }
        return found;
    }
}
