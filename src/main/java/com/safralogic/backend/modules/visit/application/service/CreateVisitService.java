package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowTime;

import java.time.Instant;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleByIdFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.shared.sync.ClientRequestResult;
import com.safralogic.backend.shared.sync.IdempotentCreation;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitByClientRequestReader;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import com.safralogic.backend.shared.sync.ClientClock;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateVisitService {

        private final VisitSavePort savePort;
        private final VisitByClientRequestReader clientRequestReader;
        private final FieldByIdReader fieldReader;
        private final ActiveCycleFindPort activeCycleFindPort;
        private final CycleByIdFindPort cycleByIdFindPort;
        private final VisitDiagnosticItemsResolver diagnosticItemsResolver;
        private final VisitAccessGuard guard;

        /**
         * Cria a visita. Com clientRequestId, a criação é idempotente por usuário: o reenvio devolve a
         * visita da primeira vez (created=false) em vez de criar outra. A busca é sempre do usuário
         * autenticado, nunca só pelo UUID.
         *
         * Fica sem @Transactional de propósito: quem perde a corrida precisa da transação do save já
         * desfeita para reler a visita. Numa transação só, o Postgres recusaria a releitura (25P02) e
         * o envio repetido viraria 500. Medido em Postgres real: 240 envios concorrentes, nenhum 5xx.
         */
        public CreateVisitResult execute(CreateVisitDomainRequest request) {
                log.info("Criando visita: fieldId={}, usuarioId={}", request.fieldId(), request.userId());

                fieldReader.findById(request.fieldId())
                                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                                                "Talhão não encontrado", request.fieldId()));

                // Reenvio com a mesma chave devolve a visita da primeira vez; em outro talhão, 409.
                // A regra é a de IdempotentCreation, a mesma dos demais módulos do cadastro.
                ClientRequestResult<Visit> result = IdempotentCreation.run(request.clientRequestId(),
                                () -> clientRequestReader.findByUserIdAndClientRequestId(request.userId(),
                                                request.clientRequestId()),
                                existing -> existing.isFromField(request.fieldId()),
                                () -> savePort.save(newVisit(request)),
                                clientRequestId -> new VisitBusinessException(
                                                VisitErrorCode.VISIT_CLIENT_REQUEST_ID_CONFLICT,
                                                "clientRequestId já usado por outra visita: " + clientRequestId));
                return new CreateVisitResult(result.value(), result.created());
        }

        /** Confere safra e itens e monta a visita nova; só roda quando o envio não é um reenvio. */
        private Visit newVisit(CreateVisitDomainRequest request) {
                Instant startedAt = ClientClock.requireNotFarFuture(request.startedAt(), "startedAt", Instant.now());
                Cycle cycle = resolveCycle(request);

                Visit visit = Visit.builder()
                                .fieldId(request.fieldId())
                                .cycleId(cycle.getId())
                                .userId(request.userId())
                                .clientRequestId(request.clientRequestId())
                                .title(request.title())
                                .date(request.date())
                                .startTime(startedAt != null ? startedAt.atZone(BrazilDateTime.ZONE).toLocalTime()
                                                : nowTime())
                                .occurredAtClient(startedAt)
                                .diagnosis(request.diagnosis())
                                .activities(request.activities())
                                .nextSteps(request.nextSteps())
                                .status(VisitStatus.OPEN)
                                .build();

                if (request.diagnosticItems() != null) {
                        // Com a chave de envio (app offline) item não encontrado é 422, não descarte silencioso (F7).
                        diagnosticItemsResolver.resolve(request.diagnosticItems(), request.userId(),
                                        request.clientRequestId() != null).forEach(visit::addDiagnosticItem);
                }

                return visit;
        }

        /**
         * Sem cycleId vale a safra ativa (web). Com ele, a safra precisa ser do talhão (a posse do
         * talhão já foi checada na facade; ciclo de outro talhão é "não encontrado") e a data da visita
         * precisa caber no período dela, para a visita feita segunda e enviada quarta não cair na safra
         * errada (F8).
         */
        private Cycle resolveCycle(CreateVisitDomainRequest request) {
                if (request.cycleId() == null) {
                        return activeCycleFindPort.findActiveByFieldId(request.fieldId())
                                        .orElseThrow(() -> new VisitBusinessException(
                                                        VisitErrorCode.VISIT_NO_ACTIVE_CYCLE,
                                                        "Nenhum ciclo ativo para o talhão: fieldId=" + request.fieldId()));
                }
                Cycle cycle = cycleByIdFindPort.findById(request.cycleId())
                                .filter(found -> request.fieldId().equals(found.getFieldId()))
                                .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                                                "Ciclo não encontrado neste talhão", request.cycleId()));
                // Safra encerrada é só leitura: não nasce visita nela, nem com a data dentro do período.
                guard.requireWritableCycle(cycle.getId(), request.userId());
                boolean beforeStart = cycle.getStartDate() != null && request.date().isBefore(cycle.getStartDate());
                boolean afterEnd = cycle.getEndDate() != null && request.date().isAfter(cycle.getEndDate());
                if (beforeStart || afterEnd) {
                        throw new VisitBusinessException(VisitErrorCode.VISIT_DATE_OUTSIDE_CYCLE,
                                        "Data da visita fora do período da safra: cycleId=" + cycle.getId());
                }
                return cycle;
        }

}
