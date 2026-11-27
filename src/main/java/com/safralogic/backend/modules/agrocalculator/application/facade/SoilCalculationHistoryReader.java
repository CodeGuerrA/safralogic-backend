package com.safralogic.backend.modules.agrocalculator.application.facade;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;

/** Papel de quem lê o histórico de cálculos de um talhão (hoje, o assistente); confere o dono em cada leitura. */
public interface SoilCalculationHistoryReader {

    /** Os cálculos mais recentes do talhão, do mais novo ao mais antigo; talhão de outra conta responde como inexistente. */
    List<SoilCalculationHistoryItem> recentHistory(Long fieldId, String userId, int limit);
}
