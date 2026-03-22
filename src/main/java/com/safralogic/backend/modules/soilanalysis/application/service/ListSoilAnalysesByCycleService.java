package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListSoilAnalysesByCycleService {

    private final SoilAnalysisListPort listPort;

    public Page<SoilAnalysis> execute(Long cycleId, Pageable pageable) {
        log.debug("Listando análises de solo por ciclo: cycleId={}", cycleId);
        return listPort.listByCycle(cycleId, pageable);
    }
}
