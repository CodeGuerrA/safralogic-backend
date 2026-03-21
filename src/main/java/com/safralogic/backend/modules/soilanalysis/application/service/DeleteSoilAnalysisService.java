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

        storageDeletePort.delete(soilAnalysis.getObjectKey());
        deletePort.delete(id);

        log.info("Análise de solo excluída: id={}", id);
    }
}
