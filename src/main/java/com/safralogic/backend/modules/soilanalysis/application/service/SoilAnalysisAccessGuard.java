package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort;

import lombok.RequiredArgsConstructor;

/**
 * Posse do laudo (SEC-01): um laudo é de quem é dono do talhão dele. Um lugar só
 * para a regra, usado por todas as entradas do módulo (facade e serviços).
 *
 * A checagem do talhão é a do FieldModuleFacade — a mesma dos cálculos do
 * talhão: outro usuário recebe "não encontrado", sem saber que o laudo existe.
 */
@Component
@RequiredArgsConstructor
public class SoilAnalysisAccessGuard {

    private final FindSoilAnalysisService findSoilAnalysisService;
    private final SoilAnalysisFindPort findPort;
    private final FieldModuleFacade fieldModuleFacade;
    private final CycleModuleFacade cycleModuleFacade;

    public SoilAnalysis requireOwned(Long soilAnalysisId, String userId) {
        SoilAnalysis report = findSoilAnalysisService.execute(soilAnalysisId);
        requireOwnedField(report.getFieldId(), userId);
        return report;
    }

    /**
     * Para quem vai alterar ou excluir o laudo: dono primeiro (404), depois a safra dele (422 se encerrada, que é só
     * leitura). Laudo sem safra não tem o que conferir; a leitura segue pelo requireOwned.
     */
    public SoilAnalysis requireOwnedWritable(Long soilAnalysisId, String userId) {
        SoilAnalysis report = requireOwned(soilAnalysisId, userId);
        if (report.getCycleId() != null) {
            cycleModuleFacade.requireWritable(report.getCycleId(), userId);
        }
        return report;
    }

    public void requireOwnedField(Long fieldId, String userId) {
        fieldModuleFacade.findFieldById(fieldId, userId);
    }

    /** O ciclo não guarda dono: a posse, conferida pelo módulo de ciclos, é a do talhão dele. */
    public void requireOwnedCycle(Long cycleId, String userId) {
        cycleModuleFacade.findById(cycleId, userId);
    }

    /** O PDF é pedido pela chave do objeto: ela precisa ser de um laudo do usuário. */
    public SoilAnalysis requireOwnedByObjectKey(String objectKey, String userId) {
        SoilAnalysis report = findPort.findByObjectKey(objectKey)
                .orElseThrow(() -> new SoilAnalysisNotFoundException(null));
        requireOwnedField(report.getFieldId(), userId);
        return report;
    }
}
