package com.safralogic.backend.modules.soilanalysis.application.service;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;

import lombok.RequiredArgsConstructor;

/** O dia do laudo mais recente de cada talhão, para a rotina de alertas (sem usuário: é rotina do sistema). */
@Service
@RequiredArgsConstructor
public class LatestSoilReportDatesService {

    private final SoilAnalysisListPort listPort;

    public Map<Long, LocalDate> execute() {
        return listPort.latestReportDateByField();
    }

    /** Só dos talhões dados (os do usuário que abriu o sino). */
    public Map<Long, LocalDate> execute(java.util.Collection<Long> fieldIds) {
        return listPort.latestReportDateByField(fieldIds);
    }
}
