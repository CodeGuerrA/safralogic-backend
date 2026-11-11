package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisDeletePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteSoilAnalysisService {

    private final SoilAnalysisFindPort findPort;
    private final SoilAnalysisDeletePort deletePort;
    private final StorageDeletePort storageDeletePort;

    public void execute(Long id) {
        log.info("Excluindo análise de solo: id={}", id);

        SoilAnalysis soilAnalysis = findPort.findById(id)
                .orElseThrow(() -> new SoilAnalysisNotFoundException(id));

        // O registro primeiro: se o banco falhar, o laudo não fica apontando para um PDF já apagado.
        // O arquivo só sai depois; se o storage falhar aqui, sobra um objeto sem dono (só custo), e o
        // pedido, que já foi atendido, não deve responder erro.
        deletePort.delete(id);
        try {
            storageDeletePort.delete(soilAnalysis.getObjectKey());
        } catch (RuntimeException e) {
            log.warn("Laudo excluído, mas o PDF ficou no storage: id={}, objectKey={}, erro={}", id,
                    soilAnalysis.getObjectKey(), e.getMessage());
        }

        log.info("Análise de solo excluída: id={}", id);
    }
}
