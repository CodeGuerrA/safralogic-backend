package com.safralogic.backend.modules.agrocalculator.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationListPort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListSoilCalculationsService {

    private final FieldModuleFacade fieldModuleFacade;
    private final SoilCalculationListPort listPort;

    public Page<SoilCalculation> execute(Long fieldId, String userId, Pageable pageable) {
        fieldModuleFacade.findFieldById(fieldId, userId);
        log.debug("Listando histórico de cálculos: fieldId={}", fieldId);
        return SpringPages.toPage(
                listPort.listByField(fieldId, SpringPages.toQuery(pageable)), pageable);
    }
}
