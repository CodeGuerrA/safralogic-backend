package com.safralogic.backend.modules.operation.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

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
 * Dois jeitos de usar: {@link #stamp} avalia e grava de uma vez (a criação, que já roda sem transação aberta); e
 * {@link #prepare} + {@link #apply}, para quem altera a operação dentro de uma transação com lock: avalia ANTES de
 * abrir a transação (uma conexão por vez, sem segurar o lock enquanto espera o ZARC) e só aplica o resultado dentro
 * dela.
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

    /**
     * O retrato calculado antes da transação, com os valores que o geraram (talhão, tipo e data). {@code proof} nulo:
     * não é plantio, a data é nula ou o ZARC falhou.
     */
    public record PreparedProof(Long fieldId, OperationType type, LocalDate date, ZarcPlantingProof proof) {
    }

    /** Calcula o retrato sem tocar na operação. Nunca lança: a falha do ZARC vai para o log e o retrato sai nulo. */
    public PreparedProof prepare(Long fieldId, OperationType type, LocalDate date, String userId) {
        if (type != OperationType.PLANTING || date == null) {
            return new PreparedProof(fieldId, type, date, null);
        }
        try {
            return new PreparedProof(fieldId, type, date,
                    toProof(evaluator.evaluate(fieldId, userId, date), LocalDateTime.now(clock)));
        } catch (RuntimeException e) {
            log.warn("context=PlantingProofRecorder, action=prepare, result=failed, fieldId={}", fieldId, e);
            return new PreparedProof(fieldId, type, date, null);
        }
    }

    /**
     * Grava na operação (já travada) o retrato calculado antes. Só vale se a operação ainda tem o talhão, o tipo e a
     * data usados no cálculo; se mudou no meio (outra requisição), fica sem retrato, nunca com o de outra data.
     */
    public void apply(Operation operation, PreparedProof prepared) {
        if (isStale(operation, prepared)) {
            log.warn("context=PlantingProofRecorder, action=apply, result=discarded, operationId={}", operation.getId());
            operation.recordZarcProof(null);
            return;
        }
        operation.recordZarcProof(prepared.proof());
    }

    /**
     * O retrato calculado antes não vale para a operação travada: não houve cálculo, ou o talhão, o tipo ou a data
     * mudaram no meio (outra requisição). Quem não aceita gravar sem o retrato certo usa isto para recalcular.
     */
    public boolean isStale(Operation operation, PreparedProof prepared) {
        return prepared == null || !Objects.equals(prepared.fieldId(), operation.getFieldId())
                || prepared.type() != operation.getType() || !Objects.equals(prepared.date(), operation.getDate());
    }

    private static ZarcPlantingProof toProof(PlantingEvaluation evaluation, LocalDateTime evaluatedAt) {
        return new ZarcPlantingProof(evaluation.status().name(), evaluation.decendio(), evaluation.riskPercent(),
                evaluation.ordinance(), evaluation.safra(), evaluation.cultivarCycleCode(),
                evaluation.managementLevel(), evaluatedAt);
    }
}
