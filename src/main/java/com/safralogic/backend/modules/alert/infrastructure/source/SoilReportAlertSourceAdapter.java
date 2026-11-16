package com.safralogic.backend.modules.alert.infrastructure.source;

import java.util.List;
import java.util.Map;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;

import lombok.RequiredArgsConstructor;

/** Junta o dia do laudo mais recente (módulo de laudos) com o dono e os nomes do talhão (módulo de talhões). */
@Component
@RequiredArgsConstructor
public class SoilReportAlertSourceAdapter implements LatestSoilReportsPort {

    private final SoilAnalysisModuleFacade soilFacade;
    private final FieldModuleFacade fieldFacade;

    @Override
    public List<SoilReportRef> findLatestReports() {
        Map<Long, LocalDate> dates = soilFacade.latestReportDateByField();
        // Talhão excluído ou de fazenda inativa não volta daqui: laudo dele não gera aviso.
        return fieldFacade.listOwnerSummaries(dates.keySet()).stream()
                .map(f -> new SoilReportRef(f.fieldId(), f.fieldName(), f.farmId(), f.farmName(), f.userId(),
                        dates.get(f.fieldId())))
                .toList();
    }
}
