package com.safralogic.backend.modules.agrocalculator.application.facade;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;

/**
 * Entrada de outros módulos (relatórios) no histórico de cálculos, para exportar
 * (CALC-11). Separada da AgroCalculatorModuleFacade, que só calcula e não lê banco.
 */
public interface SoilCalculationExportFacade {

    /** Cálculo gravado como documento, conferido o dono do talhão. */
    SoilCalculationDocument findCalculationDocument(Long id, String userId);

    /** Todos os cálculos gravados do talhão como documento, do mais novo ao mais antigo. */
    List<SoilCalculationDocument> listCalculationDocuments(Long fieldId, String userId);
}
