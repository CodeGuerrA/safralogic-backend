package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateOperationService {

    private final OperationSavePort savePort;

    // Dependência crucial (Pilar Hexagonal) para checar dados de outro Módulo
    private final FieldModuleFacade fieldFacade;

    /**
     * Instancia uma nova Operação baseada no request de domínio,
     * sanitiza os campos dependendo do tipo da operação e salva no adapter.
     */
    public Operation execute(CreateOperationDomainRequest request) {
        log.info("context=execute, action=createOperation, fieldId={}, type={}, userId={}", request.fieldId(),
                request.type(), request.userId());

        // VALIDAÇÃO CROSS-MODULE: O Relacionamento solto (Loose Coupling)
        // Antes de tentar inserir no banco, bateremos no módulo do Talhão para
        // confirmar
        // se essa Identidade (fieldId) pertence a um Talhão vivo e válido de fato.
        // Se a entidade Field não existir ou estiver inativa, ela mesma arremessa um
        // erro e pára o fluxo.
        fieldFacade.findFieldById(request.fieldId(), request.userId());

        Operation operation = Operation.builder()
                .fieldId(request.fieldId())
                .type(request.type())
                .date(request.date())
                .time(request.time())
                .area(request.area())
                .equipment(request.equipment())
                .operator(request.operator())
                .productDescription(request.productDescription())
                .dosage(request.dosage())
                .cropVariety(request.cropVariety())
                .estimatedYield(request.estimatedYield())
                .grainMoisture(request.grainMoisture())
                .destination(request.destination())
                .build();

        operation.sanitizeFieldsByType();

        return savePort.save(operation);
    }
}
