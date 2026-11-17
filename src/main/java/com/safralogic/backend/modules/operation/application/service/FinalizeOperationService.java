package com.safralogic.backend.modules.operation.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder.PreparedProof;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;
import com.safralogic.backend.shared.sync.PreconditionFailedException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinalizeOperationService {

    private final FindOperationService findOperationService;
    private final OperationUpdatePort updatePort;
    private final ApplicationEventPublisher events;
    private final OperationAccessGuard guard;
    private final PlantingProofRecorder proofRecorder;
    private final TransactionTemplate transactionTemplate;

    /**
     * Finaliza a operação. A regra (relato nulo é o cliente antigo, retentativa idêntica, relato diferente) é da
     * entidade; aqui só se traduz o resultado: grava, responde sem gravar ou recusa com 409.
     *
     * Se outra requisição mudou o talhão, o tipo ou a data entre o cálculo do ZARC (fora da transação) e a trava,
     * o retrato calculado não vale: refaz o fluxo inteiro UMA vez (avalia de novo e trava de novo). Mudando de
     * novo, falha de forma visível (412) em vez de gravar retrato nulo ou o de outra data.
     */
    public Operation execute(Long id, String userId, String completionNotes) {
        log.info("Finalizando operação: id={}, userId={}", id, userId);
        Operation finalized = attempt(id, userId, completionNotes);
        if (finalized == null) {
            log.warn("Operação mudou durante a finalização, refazendo uma vez: id={}", id);
            finalized = attempt(id, userId, completionNotes);
        }
        if (finalized == null) {
            throw new PreconditionFailedException(
                    "A operação foi alterada enquanto era finalizada. Recarregue e tente de novo.");
        }
        return finalized;
    }

    /** Uma passada do fluxo; {@code null} quando o retrato calculado ficou velho antes da trava (nada foi gravado). */
    private Operation attempt(Long id, String userId, String completionNotes) {
        // Leitura sem lock, já restrita ao dono. O ZARC é avaliado antes da transação com lock (uma conexão por vez),
        // e só se a operação ainda não está finalizada: a retentativa não grava, então não gasta a avaliação.
        Operation current = findOperationService.execute(id, userId);
        PreparedProof proof = current.getStatus() == OperationStatus.COMPLETED ? null
                : proofRecorder.prepare(current.getFieldId(), current.getType(), current.getDate(), userId);

        return transactionTemplate.execute(status -> finalizeLocked(id, userId, completionNotes, proof));
    }

    private Operation finalizeLocked(Long id, String userId, String completionNotes, PreparedProof proof) {
        Operation operation = findOperationService.executeForUpdate(id, userId);
        return switch (operation.complete(completionNotes)) {
            case UNCHANGED -> {
                log.info("Finalização repetida, nada a mudar: id={}", id);
                yield operation;
            }
            case NOTES_CONFLICT -> throw new OperationBusinessException(
                    OperationErrorCode.OPERATION_COMPLETION_NOTES_CONFLICT,
                    "Operação já finalizada com outro relato; reabra para mudar o relato.", id);
            case COMPLETED -> {
                // Só a finalização que grava é escrita: o reenvio idêntico (UNCHANGED) segue respondendo. A recusa
                // sai antes do update, e a operação em memória não é gravada.
                guard.requireWritableCycle(operation.getCycleId(), userId);
                if (completionNotes == null) {
                    log.info("Finalização sem relato (cliente antigo): id={}", id);
                }
                if (proofRecorder.isStale(operation, proof)) {
                    yield null;
                }
                proofRecorder.apply(operation, proof);
                Operation saved = updatePort.update(operation);
                // Só no COMPLETED: a retentativa (UNCHANGED) não pode baixar o estoque de novo.
                // Síncrono e na mesma transação: quem escuta (estoque) pode recusar e a finalização volta atrás.
                events.publishEvent(new OperationCompletedEvent(saved.getId(), saved.getFieldId(),
                        saved.getCycleId(), saved.getDate(), userId));
                log.info("Operação finalizada: id={}", saved.getId());
                yield saved;
            }
        };
    }
}
