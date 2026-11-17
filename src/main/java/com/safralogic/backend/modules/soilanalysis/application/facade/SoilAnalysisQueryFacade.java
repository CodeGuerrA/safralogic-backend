package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesByCycleService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysisLayersService;
import com.safralogic.backend.modules.soilanalysis.application.service.SoilAnalysisAccessGuard;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilLayerSample;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilReportSummary;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

import lombok.RequiredArgsConstructor;

/**
 * Leituras de laudo para quem consulta de fora do módulo (o ZARC). Só lê: a gravação fica na
 * {@link SoilAnalysisModuleFacade}. A posse (SEC-01) é conferida aqui, pelo guarda, antes de qualquer leitura.
 */
@Component
@RequiredArgsConstructor
public class SoilAnalysisQueryFacade implements SoilReportReader {

    private final SoilAnalysisAccessGuard guard;
    private final ListSoilAnalysesService listService;
    private final ListSoilAnalysesByCycleService listByCycleService;
    private final ListSoilAnalysisLayersService listLayersService;

    @Override
    public Page<SoilReportSummary> listByField(Long fieldId, Pageable pageable, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return listService.execute(fieldId, pageable).map(SoilAnalysisQueryFacade::toSummary);
    }

    @Override
    public Page<SoilReportSummary> listByCycle(Long cycleId, Pageable pageable, String userId) {
        guard.requireOwnedCycle(cycleId, userId);
        return listByCycleService.execute(cycleId, pageable).map(SoilAnalysisQueryFacade::toSummary);
    }

    @Override
    public List<SoilLayerSample> listLayers(Long id, String userId) {
        guard.requireOwned(id, userId);
        return listLayersService.execute(id).stream().map(SoilAnalysisQueryFacade::toSample).toList();
    }

    private static SoilReportSummary toSummary(SoilAnalysis report) {
        return new SoilReportSummary(report.getId(), report.getFieldId());
    }

    private static SoilLayerSample toSample(SoilAnalysisLayer layer) {
        return new SoilLayerSample(layer.getFieldId(), layer.getDepthFromCm(), layer.getDepthToCm(),
                layer.getClayPercent(), layer.getSiltPercent(), layer.getSandPercent());
    }
}
