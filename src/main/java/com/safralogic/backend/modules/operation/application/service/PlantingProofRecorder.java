package com.safralogic.backend.modules.operation.application.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.model.ZarcPlantingProof;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Grava na operação de plantio o retrato do ZARC (a prova de que a data estava dentro ou fora da janela). Chamado
 * ao criar, ao mudar a data, ao remarcar e ao finalizar: a última avaliação vale. Outro tipo de operação não chama o
 * ZARC e fica sem retrato (se a operação deixou de ser plantio, o retrato antigo sai).
 *
 * O ZARC falhar NUNCA impede gravar a operação: a falha vai para o log e o retrato fica nulo, porque um retrato
 * velho de outra data seria uma prova falsa.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlantingProofRecorder {

    private final PlantingEvaluator evaluator;
    private final Clock clock;

    public void stamp(Operation operation, String userId) {
        if (operation.getType() != OperationType.PLANTING || operation.getDate() == null) {
            operation.recordZarcProof(null);
            return;
        }
        try {
            operation.recordZarcProof(toProof(evaluator.evaluate(operation.getFieldId(), userId, operation.getDate()),
                    LocalDateTime.now(clock)));
        } catch (RuntimeException e) {
            log.warn("context=PlantingProofRecorder, action=stamp, result=failed, operationId={}, fieldId={}",
                    operation.getId(), operation.getFieldId(), e);
            operation.recordZarcProof(null);
        }
    }

    private static ZarcPlantingProof toProof(PlantingEvaluation evaluation, LocalDateTime evaluatedAt) {
        return new ZarcPlantingProof(evaluation.status().name(), evaluation.decendio(), evaluation.riskPercent(),
                evaluation.ordinance(), evaluation.safra(), evaluation.cultivarCycleCode(),
                evaluation.managementLevel(), evaluatedAt);
    }
}
