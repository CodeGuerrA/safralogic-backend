package com.safralogic.backend.modules.operation.application.service;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por reagendar uma operação existente (alterar data e
 * hora).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RescheduleOperationService {

    private final OperationFindPort findPort;
    private final OperationUpdatePort updatePort;

    @Transactional
    public Operation execute(String userId, Long operationId, LocalDate newDate, LocalTime newTime) {
        log.info("context=execute, action=rescheduleOperation, operationId={}, newDate={}, newTime={}, userId={}",
                operationId, newDate, newTime, userId);

        /*
         * 1. Busca a operação JÁ restrita ao dono. Antes usava findById puro e tinha
         * um TODO pedindo a verificação de posse — na prática, qualquer usuário
         * autenticado reagendava a operação de outro sabendo o id. Filtrar na
         * consulta resolve e ainda faz o registro alheio responder como inexistente,
         * sem revelar que aquele id existe.
         */
        Operation operation = findPort.findByIdAndUserId(operationId, userId)
                .orElseThrow(() -> new OperationBusinessException(
                        OperationErrorCode.OPERATION_NOT_FOUND,
                        "Operação não encontrada.", operationId));

        // 2. Atualiza os dados (preservando o que não mudou)
        Operation updatedOperation = Operation.builder()
                .id(operation.getId())
                .fieldId(operation.getFieldId())
                .cycleId(operation.getCycleId())
                .type(operation.getType())
                .date(newDate) // O que mudou
                .time(newTime) // O que mudou
                .area(operation.getArea())
                .equipment(operation.getEquipment())
                .operator(operation.getOperator())
                .status(operation.getStatus())
                .productDescription(operation.getProductDescription())
                .dosage(operation.getDosage())
                .cropVariety(operation.getCropVariety())
                .estimatedYield(operation.getEstimatedYield())
                .grainMoisture(operation.getGrainMoisture())
                .destination(operation.getDestination())
                .build();

        // 3. Salva no banco
        return updatePort.update(updatedOperation);
    }
}
