package com.safralogic.backend.modules.agrocalculator.application.facade;

import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.service.FindSoilCalculationDocumentService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SoilCalculationExportFacadeImpl implements SoilCalculationExportFacade {

    private final FindSoilCalculationDocumentService findDocumentService;

    @Override
    public SoilCalculationDocument findCalculationDocument(Long id, String userId) {
        return findDocumentService.findDocument(id, userId);
    }

    @Override
    public List<SoilCalculationDocument> listCalculationDocuments(Long fieldId, String userId) {
        return findDocumentService.listDocuments(fieldId, userId);
    }
}
