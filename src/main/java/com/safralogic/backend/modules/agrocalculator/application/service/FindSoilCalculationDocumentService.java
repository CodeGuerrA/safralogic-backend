package com.safralogic.backend.modules.agrocalculator.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocumentAssembler;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationNotFoundException;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationListPort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

import lombok.RequiredArgsConstructor;

/**
 * Os cálculos gravados como documento, para a exportação (CALC-11). O dono do talhão é
 * conferido antes de montar, como na exclusão: outro usuário recebe "não encontrado".
 */
@Service
@RequiredArgsConstructor
public class FindSoilCalculationDocumentService {

    private final FieldModuleFacade fieldModuleFacade;
    private final SoilCalculationFindPort findPort;
    private final SoilCalculationListPort listPort;
    private final SoilCalculationDocumentAssembler assembler;

    public SoilCalculationDocument findDocument(Long id, String userId) {
        SoilCalculation calculation = findPort.findById(id)
                .orElseThrow(() -> new SoilCalculationNotFoundException(id));
        fieldModuleFacade.findFieldById(calculation.getFieldId(), userId);
        return assembler.assemble(calculation);
    }

    public List<SoilCalculationDocument> listDocuments(Long fieldId, String userId) {
        fieldModuleFacade.findFieldById(fieldId, userId);
        return listPort.listAllByField(fieldId).stream().map(assembler::assemble).toList();
    }
}
