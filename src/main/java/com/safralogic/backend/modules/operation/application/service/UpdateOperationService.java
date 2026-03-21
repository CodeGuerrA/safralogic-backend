package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.dto.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por atualizar os dados de uma operação agrícola.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateOperationService {

    private final FindOperationService findOperationService;
    private final OperationUpdatePort updatePort;

    /**
     * Atualiza os dados de uma operação existente.
     *
     * @param request dados para atualização
     * @return operação atualizada
     */
    public Operation execute(UpdateOperationDomainRequest request) {
        log.info("Iniciando atualizacao de operacao: id={}, userId={}", request.id(), request.userId());

        Operation existing = findOperationService.execute(request.id(), request.userId());

        existing.setFieldId(request.fieldId());
        existing.setCycleId(request.cycleId());
        existing.setType(request.type());
        existing.setDate(request.date());
        existing.setTime(request.time());
        existing.setArea(request.area());
        existing.setEquipment(request.equipment());
        existing.setOperator(request.operator());
        existing.setProductDescription(request.productDescription());
        existing.setDosage(request.dosage());
        existing.setCropVariety(request.cropVariety());
        existing.setEstimatedYield(request.estimatedYield());
        existing.setGrainMoisture(request.grainMoisture());
        existing.setDestination(request.destination());

        existing.sanitizeFieldsByType();

        return updatePort.update(existing);
    }
}
