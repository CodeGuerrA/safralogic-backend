package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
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

        // Validação de Área: a edição não troca o talhão; o limite é o do talhão da própria operação
        Field field = fieldFindPort.findById(existing.getFieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", existing.getFieldId()));

        if (request.area().compareTo(field.getArea()) > 0) {
            String errMsg = String.format(
                    "A área ajustada (%.2f ha) supera o limite total do talhão '%s' (%.2f ha).",
                    request.area(), field.getIdentification(), field.getArea());
            throw new OperationBusinessException(OperationErrorCode.OPERATION_INVALID_AREA, errMsg, existing.getId());
        }

        // Centralizado na entidade: mapeamento e limpeza de campos
        existing.update(request);

        return updatePort.update(existing);
    }
}
