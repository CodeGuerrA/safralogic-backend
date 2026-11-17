package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder.PreparedProof;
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
    private final FieldByIdReader fieldReader;
    private final OperationAccessGuard guard;
    private final PlantingProofRecorder proofRecorder;
    private final TransactionTemplate transactionTemplate;

    /**
     * Atualiza os dados de uma operação existente.
     *
     * @param request dados para atualização
     * @return operação atualizada
     */
    public Operation execute(UpdateOperationDomainRequest request) {
        log.info("Iniciando atualizacao de operacao: id={}, userId={}", request.id(), request.userId());

        // Leitura sem lock, já restrita ao dono (outra conta: 404 antes de qualquer coisa). O ZARC é avaliado aqui,
        // fora da transação com lock, para a requisição não segurar duas conexões do pool.
        Operation current = findOperationService.execute(request.id(), request.userId());
        PreparedProof proof = proofRecorder.prepare(current.getFieldId(), request.type(), request.date(),
                request.userId());

        return transactionTemplate.execute(status -> {
            Operation existing = findOperationService.executeForUpdate(request.id(), request.userId());
            // Dono confirmado pela busca acima; só então a recusa por safra encerrada (não vaza a existência).
            guard.requireWritableCycle(existing.getCycleId(), request.userId());

            // Validação de Área: a edição não troca o talhão; o limite é o do talhão da própria operação
            Field field = fieldReader.findById(existing.getFieldId())
                    .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                            "Talhão não encontrado", existing.getFieldId()));

            OperationAreaPolicy.requireWithin(request.area(), field, existing.getId());

            // Centralizado na entidade: mapeamento e limpeza de campos
            existing.update(request);
            proofRecorder.apply(existing, proof);

            return updatePort.update(existing);
        });
    }
}
