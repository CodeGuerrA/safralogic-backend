package com.safralogic.backend.modules.agrocalculator.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationNotFoundException;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * A exclusão revalida o dono pelo talhão do próprio registro: conhecer o id do
 * cálculo não pode bastar para apagar histórico de outro usuário.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteSoilCalculationService {

    private final FieldModuleFacade fieldModuleFacade;
    private final SoilCalculationFindPort findPort;
    private final SoilCalculationDeletePort deletePort;

    public void execute(Long id, String userId) {
        SoilCalculation calculation = findPort.findById(id)
                .orElseThrow(() -> new SoilCalculationNotFoundException(id));

        fieldModuleFacade.findFieldById(calculation.getFieldId(), userId);

        deletePort.delete(id);
        log.info("Cálculo agronômico excluído: id={}, fieldId={}", id, calculation.getFieldId());
    }
}
