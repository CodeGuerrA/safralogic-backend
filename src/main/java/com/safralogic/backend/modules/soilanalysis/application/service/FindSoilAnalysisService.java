package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindSoilAnalysisService {

    private final SoilAnalysisFindPort findPort;

    public SoilAnalysis execute(Long id) {
        log.debug("Buscando análise de solo: id={}", id);
        return findPort.findById(id)
                .orElseThrow(() -> new SoilAnalysisNotFoundException(id));
    }
}
