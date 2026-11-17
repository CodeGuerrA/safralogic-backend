package com.safralogic.backend.modules.alert.infrastructure.source;

import java.util.List;
import java.util.Map;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.field.application.facade.FieldOwnerSummaryLister;
import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;

import lombok.RequiredArgsConstructor;

/** Junta o dia do laudo mais recente (módulo de laudos) com o dono e os nomes do talhão (módulo de talhões). */
@Component
@RequiredArgsConstructor
public class SoilReportAlertSourceAdapter implements LatestSoilReportsPort {

    private final SoilAnalysisModuleFacade soilFacade;
    private final FieldOwnerSummaryLister fieldSummaryLister;

    @Override
    public List<SoilReportRef> findLatestReports() {
        Map<Long, LocalDate> dates = soilFacade.latestReportDateByField();
        // Talhão excluído ou de fazenda inativa não volta daqui: laudo dele não gera aviso.
        return toRefs(fieldSummaryLister.listOwnerSummaries(dates.keySet()), dates);
    }

    @Override
    public List<SoilReportRef> findLatestReports(String userId) {
        // Primeiro os talhões do usuário (no banco), depois só o laudo desses talhões (no banco).
        List<FieldOwnerSummary> fields = fieldSummaryLister.listOwnerSummariesByUser(userId);
        Map<Long, LocalDate> dates = soilFacade.latestReportDateByField(fields.stream().map(FieldOwnerSummary::fieldId).toList());
        return toRefs(fields.stream().filter(f -> dates.containsKey(f.fieldId())).toList(), dates);
    }

    private List<SoilReportRef> toRefs(List<FieldOwnerSummary> fields, Map<Long, LocalDate> dates) {
        return fields.stream()
                .map(f -> new SoilReportRef(f.fieldId(), f.fieldName(), f.farmId(), f.farmName(), f.userId(),
                        dates.get(f.fieldId())))
                .toList();
    }
}
