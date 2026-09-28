package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * Reprocessar a leitura a pedido do agrônomo. Relê o PDF e regrava as camadas:
 * num laudo revisado isso apagaria as correções, então só segue com force.
 */
@Service
@RequiredArgsConstructor
public class ReextractSoilAnalysisService {

    private final FindSoilAnalysisService findSoilAnalysisService;
    private final FieldModuleFacade fieldModuleFacade;
    private final ExtractSoilAnalysisService extractService;

    public void execute(Long soilAnalysisId, boolean force, String userId) {
        SoilAnalysis analysis = findSoilAnalysisService.execute(soilAnalysisId);
        fieldModuleFacade.findFieldById(analysis.getFieldId(), userId);

        if (analysis.getExtractionStatus() == ExtractionStatus.REVIEWED && !force) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_ALREADY_REVIEWED,
                    "Laudo " + soilAnalysisId + " revisado: reprocessar apagaria a revisão");
        }
        extractService.execute(soilAnalysisId);
    }
}
