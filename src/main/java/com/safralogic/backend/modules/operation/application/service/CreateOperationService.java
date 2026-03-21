package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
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
    private final FieldFindPort fieldFindPort;

    /**
     * Instancia uma nova Operação baseada no request de domínio,
     * sanitiza os campos dependendo do tipo da operação e salva no adapter.
     */
    public Operation execute(CreateOperationDomainRequest request) {
        log.info("context=execute, action=createOperation, fieldId={}, type={}, userId={}", request.fieldId(),
                request.type(), request.userId());

        // Valida se o talhão existe e está ativo antes de criar a operação
        fieldFindPort.findById(request.fieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", request.fieldId()));

        Operation operation = Operation.builder()
                .fieldId(request.fieldId())
                .cycleId(request.cycleId())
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
