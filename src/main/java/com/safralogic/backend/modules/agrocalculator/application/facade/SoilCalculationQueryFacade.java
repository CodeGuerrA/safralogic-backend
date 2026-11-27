package com.safralogic.backend.modules.agrocalculator.application.facade;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocumentAssembler;
import com.safralogic.backend.modules.agrocalculator.application.service.ListSoilCalculationsService;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

import lombok.RequiredArgsConstructor;

/** Consultas ao histórico de cálculos para quem lê de fora do módulo (o assistente). Só lê. */
@Component
@RequiredArgsConstructor
public class SoilCalculationQueryFacade implements SoilCalculationHistoryReader {

    private final ListSoilCalculationsService listService;
    private final SoilCalculationDocumentAssembler assembler;

    @Override
    public List<SoilCalculationHistoryItem> recentHistory(Long fieldId, String userId, int limit) {
        // O serviço confere o dono do talhão antes de listar, e a lista já vem do mais recente ao mais antigo.
        return listService.execute(fieldId, userId, PageRequest.of(0, limit)).getContent().stream()
                .map(this::toItem).toList();
    }

    private SoilCalculationHistoryItem toItem(SoilCalculation calculation) {
        List<SoilCalculationHistoryItem.ResultValue> results = assembler.assembleResults(calculation).stream()
                .map(value -> new SoilCalculationHistoryItem.ResultValue(value.label(), value.value(), value.unit()))
                .toList();
        return new SoilCalculationHistoryItem(calculation.getMethodName(), calculation.getFormula(),
                calculation.getSource(),
                calculation.getReportOrigin() == null ? null : calculation.getReportOrigin().description(),
                calculation.isGeneratedAutomatically(), results, calculation.getCreatedAt());
    }
}
