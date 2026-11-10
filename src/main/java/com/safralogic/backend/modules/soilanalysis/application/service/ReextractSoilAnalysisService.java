package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisUploadedEvent;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;

import lombok.RequiredArgsConstructor;

/**
 * Reprocessar a leitura a pedido do agrônomo. Relê o PDF e regrava as camadas:
 * num laudo revisado isso apagaria as correções, então só segue com force.
 */
@Service
@RequiredArgsConstructor
public class ReextractSoilAnalysisService {

    private final SoilAnalysisAccessGuard guard;
    private final SoilAnalysisSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    public void execute(Long soilAnalysisId, boolean force, String userId) {
        SoilAnalysis analysis = guard.requireOwned(soilAnalysisId, userId);

        if (analysis.getExtractionStatus() == ExtractionStatus.REVIEWED && !force) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_ALREADY_REVIEWED,
                    "Laudo " + soilAnalysisId + " revisado: reprocessar apagaria a revisão");
        }
        if (analysis.getExtractionStatus() == ExtractionStatus.PENDING) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS,
                    "Laudo " + soilAnalysisId + " já está em leitura");
        }
        // Marca antes de responder (é o que barra o segundo clique) e deixa a leitura para o pool do
        // upload, o mesmo caminho assíncrono: a requisição não espera o modelo.
        savePort.save(analysis.toBuilder().extractionStatus(ExtractionStatus.PENDING).build());
        eventPublisher.publishEvent(new SoilAnalysisUploadedEvent(soilAnalysisId, userId));
    }
}
