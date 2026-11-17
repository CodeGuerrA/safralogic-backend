package com.safralogic.backend.modules.operation.application.service;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder.PreparedProof;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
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

    private final FindOperationService findOperationService;
    private final OperationUpdatePort updatePort;
    private final OperationAccessGuard guard;
    private final PlantingProofRecorder proofRecorder;
    private final TransactionTemplate transactionTemplate;

    public Operation execute(String userId, Long operationId, LocalDate newDate, LocalTime newTime) {
        log.info("context=execute, action=rescheduleOperation, operationId={}, newDate={}, newTime={}, userId={}",
                operationId, newDate, newTime, userId);

        // Leitura sem lock, já restrita ao dono (ver 1 abaixo): o ZARC é avaliado antes da transação com lock,
        // para a requisição não segurar duas conexões do pool.
        Operation current = findOperationService.execute(operationId, userId);
        PreparedProof proof = proofRecorder.prepare(current.getFieldId(), current.getType(), newDate, userId);

        return transactionTemplate.execute(status -> {
            /*
             * 1. Busca a operação JÁ restrita ao dono. Antes usava findById puro e tinha
             * um TODO pedindo a verificação de posse — na prática, qualquer usuário
             * autenticado reagendava a operação de outro sabendo o id. Filtrar na
             * consulta resolve e ainda faz o registro alheio responder como inexistente,
             * sem revelar que aquele id existe.
             */
            Operation operation = findOperationService.executeForUpdate(operationId, userId);
            guard.requireWritableCycle(operation.getCycleId(), userId);

            /*
             * 2. Delega a mudança à própria entidade: é ela que sabe que operação
             * concluída não se reagenda, e o mesmo caminho vale para a ferramenta
             * da IA. O builder manual que existia aqui copiava campo a campo e não
             * olhava o status -- qualquer campo novo na entidade passaria a ser
             * silenciosamente perdido no reagendamento.
             */
            operation.reschedule(newDate, newTime);
            proofRecorder.apply(operation, proof);

            // 3. Salva no banco
            return updatePort.update(operation);
        });
    }
}
