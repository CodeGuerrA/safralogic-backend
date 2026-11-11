package com.safralogic.backend.modules.operation.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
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
        private final CycleFindPort cycleFindPort;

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

                if (request.clientRequestId() != null) {
                        Optional<Operation> alreadySent = findAlreadySent(request);
                        if (alreadySent.isPresent()) {
                                return alreadySentResult(alreadySent.get(), request);
                        }
                }

                Long cycleId = resolveCycleId(request);

                // Validação de Área: Não pode ser maior que a área do talhão
                if (request.area().compareTo(field.getArea()) > 0) {
                        String errMsg = String.format(
                                        "A área da operação (%.2f ha) não pode ser maior que a área do talhão '%s' (%.2f ha).",
                                        request.area(), field.getIdentification(), field.getArea());
                        throw new OperationBusinessException(OperationErrorCode.OPERATION_INVALID_AREA, errMsg, null);
                }

                // A safra precisa ser do talhão da operação, como na visita.
                Cycle cycle = cycleFindPort.findById(cycleId)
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
                                .createdBy(request.userId())
                                .clientRequestId(request.clientRequestId())
                                .build();

                operation.sanitizeFieldsByType();
                try {
                        return new CreateOperationResult(savePort.save(operation), true);
                } catch (DuplicateClientRequestException raceLost) {
                        // Dois envios simultâneos: o outro gravou primeiro. Relê a operação dele.
                        log.info("Envio simultâneo com o mesmo clientRequestId: relendo a operação existente");
                        return findAlreadySent(request)
                                        .map(existing -> alreadySentResult(existing, request))
                                        .orElseThrow(() -> clientRequestConflict(request));
                }
        }

        private Optional<Operation> findAlreadySent(CreateOperationDomainRequest request) {
                return findPort.findByCreatorAndClientRequestId(request.userId(), request.clientRequestId());
        }

        private CreateOperationResult alreadySentResult(Operation existing, CreateOperationDomainRequest request) {
                if (!existing.isFromField(request.fieldId())) {
                        throw clientRequestConflict(request);
                }
                log.info("Envio repetido: devolvendo a operação existente id={}", existing.getId());
                return new CreateOperationResult(existing, false);
        }

        /** UUID já gasto por operação de outro talhão ou por operação excluída (a constraint o mantém preso). */
        private OperationBusinessException clientRequestConflict(CreateOperationDomainRequest request) {
                return new OperationBusinessException(OperationErrorCode.OPERATION_CLIENT_REQUEST_ID_CONFLICT,
                                "clientRequestId já usado por outra operação: " + request.clientRequestId(), null);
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
