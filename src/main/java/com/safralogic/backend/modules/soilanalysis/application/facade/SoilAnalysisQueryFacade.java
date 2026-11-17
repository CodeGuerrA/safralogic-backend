package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final ObjectMapper objectMapper;

    @Override
    public Page<SoilReportSummary> listByField(Long fieldId, Pageable pageable, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return listService.execute(fieldId, pageable).map(this::toSummary);
    }

    @Override
    public Page<SoilReportSummary> listByCycle(Long cycleId, Pageable pageable, String userId) {
        guard.requireOwnedCycle(cycleId, userId);
        return listByCycleService.execute(cycleId, pageable).map(this::toSummary);
    }

    @Override
    public List<SoilLayerSample> listLayers(Long id, String userId) {
        guard.requireOwned(id, userId);
        return listLayersService.execute(id).stream().map(SoilAnalysisQueryFacade::toSample).toList();
    }

    private SoilReportSummary toSummary(SoilAnalysis report) {
        return new SoilReportSummary(report.getId(), report.getFieldId(), report.getFileName(),
                printedReportDate(report.getRawExtraction()),
                report.getCreatedAt() == null ? null : report.getCreatedAt().toLocalDate());
    }

    /**
     * O dia que o laboratório imprimiu no laudo, como a leitura o guardou em {@code rawExtraction} (campo
     * {@code reportDate}, AAAA-MM-DD). Nulo quando o PDF não traz a data ou a leitura não a entendeu: quem consulta
     * cai então no dia do envio, e uma data mal lida nunca derruba a avaliação do ZARC.
     */
    private LocalDate printedReportDate(String rawExtraction) {
        if (rawExtraction == null || rawExtraction.isBlank()) {
            return null;
        }
        try {
            String printed = objectMapper.readTree(rawExtraction).path("reportDate").asText(null);
            return printed == null || printed.isBlank() ? null : LocalDate.parse(printed.trim());
        } catch (JsonProcessingException | DateTimeParseException e) {
            return null;
        }
    }

    private static SoilLayerSample toSample(SoilAnalysisLayer layer) {
        return new SoilLayerSample(layer.getFieldId(), layer.getDepthFromCm(), layer.getDepthToCm(),
                layer.getClayPercent(), layer.getSiltPercent(), layer.getSandPercent());
    }
}
