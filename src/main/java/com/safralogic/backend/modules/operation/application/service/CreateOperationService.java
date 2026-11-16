package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleByIdFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.shared.sync.ClientRequestResult;
import com.safralogic.backend.shared.sync.IdempotentCreation;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateOperationService {

        private final OperationSavePort savePort;
        private final OperationFindPort findPort;
        private final FieldFindPort fieldFindPort;
        private final ActiveCycleFindPort activeCycleFindPort;
        private final CycleByIdFindPort cycleByIdFindPort;

        /**
         * Cria a operação. Com clientRequestId, a criação é idempotente por usuário: o reenvio devolve a
         * operação da primeira vez (created=false) em vez de criar outra.
         *
         * Fica sem @Transactional de propósito: quem perde a corrida precisa da transação do save já
         * desfeita para reler a operação (no Postgres, a transação abortada recusa a releitura).
         */
        public CreateOperationResult execute(CreateOperationDomainRequest request) {
                log.info("context=execute, action=createOperation, fieldId={}, type={}, userId={}", request.fieldId(),
                                request.type(), request.userId());

                Field field = fieldFindPort.findById(request.fieldId())
                                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                                                "Talhão não encontrado", request.fieldId()));

                // Reenvio com a mesma chave devolve a operação da primeira vez; em outro talhão, 409.
                // A regra é a de IdempotentCreation, a mesma dos demais módulos do cadastro.
                ClientRequestResult<Operation> result = IdempotentCreation.run(request.clientRequestId(),
                                () -> findPort.findByCreatorAndClientRequestId(request.userId(),
                                                request.clientRequestId()),
                                existing -> existing.isFromField(request.fieldId()),
                                () -> savePort.save(validatedNewOperation(request, field)),
                                clientRequestId -> new OperationBusinessException(
                                                OperationErrorCode.OPERATION_CLIENT_REQUEST_ID_CONFLICT,
                                                "clientRequestId já usado por outra operação: " + clientRequestId,
                                                null));
                return new CreateOperationResult(result.value(), result.created());
        }

        /** Confere safra e área e monta a operação nova; só roda quando o envio não é um reenvio. */
        private Operation validatedNewOperation(CreateOperationDomainRequest request, Field field) {
                Long cycleId = resolveCycleId(request);

                OperationAreaPolicy.requireWithin(request.area(), field, null);

                // A safra precisa ser do talhão da operação, como na visita.
                Cycle cycle = cycleByIdFindPort.findById(cycleId)
                                .filter(found -> found.isFromField(request.fieldId()))
                                .orElseThrow(() -> new CycleNotFoundException(
                                                CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                                                "Ciclo não encontrado neste talhão", cycleId));

                // E tem de estar em andamento: o encerramento exige zero operação pendente.
                if (cycle.getStatus() == CycleStatus.COMPLETED) {
                        throw new OperationBusinessException(OperationErrorCode.OPERATION_CYCLE_COMPLETED,
                                        "Safra encerrada: não aceita operação nova. cycleId=" + cycleId, null);
                }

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
                                .cost(request.cost())
                                .createdBy(request.userId())
                                .clientRequestId(request.clientRequestId())
                                .build();

                operation.sanitizeFieldsByType();
                return operation;
        }

        /**
         * cycleId é opcional no contrato: sem ele vale o ciclo ativo do talhão, como na visita. O 422
         * só sai depois de conferir, para a mensagem "sem safra ativa" nunca ser falsa.
         */
        private Long resolveCycleId(CreateOperationDomainRequest request) {
                if (request.cycleId() != null) {
                        return request.cycleId();
                }
                return activeCycleFindPort.findActiveByFieldId(request.fieldId())
                                .map(Cycle::getId)
                                .orElseThrow(() -> new OperationBusinessException(
                                                OperationErrorCode.OPERATION_NO_ACTIVE_CYCLE,
                                                "Operação sem ciclo: o talhão não tem safra ativa. fieldId=" + request.fieldId(),
                                                null));
        }
}
