package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateOperationService {

        private final OperationSavePort savePort;
        private final FieldFindPort fieldFindPort;
        private final CycleFindPort cycleFindPort;

        public Operation execute(CreateOperationDomainRequest request) {
                log.info("context=execute, action=createOperation, fieldId={}, type={}, userId={}", request.fieldId(),
                                request.type(), request.userId());

                Field field = fieldFindPort.findById(request.fieldId())
                                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                                                "Talhão não encontrado", request.fieldId()));

                Long cycleId = resolveCycleId(request);

                // Validação de Área: Não pode ser maior que a área do talhão
                if (request.area().compareTo(field.getArea()) > 0) {
                        String errMsg = String.format(
                                        "A área da operação (%.2f ha) não pode ser maior que a área do talhão '%s' (%.2f ha).",
                                        request.area(), field.getIdentification(), field.getArea());
                        throw new OperationBusinessException(OperationErrorCode.OPERATION_INVALID_AREA, errMsg, null);
                }

                cycleFindPort.findById(cycleId)
                                .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND,
                                                "Ciclo não encontrado", cycleId));

                Operation operation = Operation.builder()
                                .fieldId(request.fieldId())
                                .cycleId(cycleId)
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

        /**
         * cycleId é opcional no contrato: sem ele vale o ciclo ativo do talhão, como na visita. O 422
         * só sai depois de conferir, para a mensagem "sem safra ativa" nunca ser falsa.
         */
        private Long resolveCycleId(CreateOperationDomainRequest request) {
                if (request.cycleId() != null) {
                        return request.cycleId();
                }
                return cycleFindPort.findActiveByFieldId(request.fieldId())
                                .map(Cycle::getId)
                                .orElseThrow(() -> new OperationBusinessException(
                                                OperationErrorCode.OPERATION_NO_ACTIVE_CYCLE,
                                                "Operação sem ciclo: o talhão não tem safra ativa. fieldId=" + request.fieldId(),
                                                null));
        }
}
