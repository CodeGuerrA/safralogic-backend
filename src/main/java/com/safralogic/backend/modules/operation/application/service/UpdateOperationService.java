package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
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
    private final FieldFindPort fieldFindPort;
    private final OperationAccessGuard guard;
    private final PlantingProofRecorder proofRecorder;

    /**
     * Atualiza os dados de uma operação existente.
     *
     * @param request dados para atualização
     * @return operação atualizada
     */
    @Transactional
    public Operation execute(UpdateOperationDomainRequest request) {
        log.info("Iniciando atualizacao de operacao: id={}, userId={}", request.id(), request.userId());

        Operation existing = findOperationService.executeForUpdate(request.id(), request.userId());
        // Dono confirmado pela busca acima; só então a recusa por safra encerrada (não vaza a existência).
        guard.requireWritableCycle(existing.getCycleId(), request.userId());

        // Validação de Área: a edição não troca o talhão; o limite é o do talhão da própria operação
        Field field = fieldFindPort.findById(existing.getFieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", existing.getFieldId()));

        OperationAreaPolicy.requireWithin(request.area(), field, existing.getId());

        // Centralizado na entidade: mapeamento e limpeza de campos
        existing.update(request);
        proofRecorder.stamp(existing, request.userId());

        return updatePort.update(existing);
    }
}
