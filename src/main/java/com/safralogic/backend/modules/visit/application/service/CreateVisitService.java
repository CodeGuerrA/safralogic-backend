package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowTime;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.DuplicateClientRequestException;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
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
        private final VisitFindPort visitFindPort;
        private final FieldFindPort fieldFindPort;
        private final CycleFindPort cycleFindPort;
        private final VisitDiagnosticItemsResolver diagnosticItemsResolver;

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
                log.info("Criando visita: fieldId={}, usuarioId={}", request.fieldId(), request.usuarioId());

                fieldFindPort.findById(request.fieldId())
                                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                                                "Talhão não encontrado", request.fieldId()));

                if (request.clientRequestId() != null) {
                        Optional<Visit> alreadySent = findAlreadySent(request);
                        if (alreadySent.isPresent()) {
                                return alreadySentResult(alreadySent.get(), request);
                        }
                }

                Instant startedAt = ClientClock.requireNotFarFuture(request.startedAt(), "startedAt", Instant.now());
                Cycle cycle = resolveCycle(request);

                Visit visit = Visit.builder()
                                .fieldId(request.fieldId())
                                .cycleId(cycle.getId())
                                .usuarioId(request.usuarioId())
                                .clientRequestId(request.clientRequestId())
                                .title(request.title())
                                .date(request.date())
                                .horaInicio(startedAt != null ? startedAt.atZone(BrazilDateTime.ZONE).toLocalTime()
                                                : nowTime())
                                .occurredAtClient(startedAt)
                                .diagnostico(request.diagnostico())
                                .atividades(request.atividades())
                                .proximasEtapas(request.proximasEtapas())
                                .status(VisitStatus.OPEN)
                                .build();

                if (request.diagnosticItems() != null) {
                        // Com a chave de envio (app offline) item não encontrado é 422, não descarte silencioso (F7).
                        diagnosticItemsResolver.resolve(request.diagnosticItems(), request.usuarioId(),
                                        request.clientRequestId() != null).forEach(visit::addDiagnosticItem);
                }

                try {
                        Visit saved = savePort.save(visit);
                        log.info("Visita criada: id={}, fieldId={}", saved.getId(), saved.getFieldId());
                        return new CreateVisitResult(saved, true);
                } catch (DuplicateClientRequestException raceLost) {
                        // Dois envios simultâneos: o outro gravou primeiro. Relê a visita dele.
                        log.info("Envio simultâneo com o mesmo clientRequestId: relendo a visita existente");
                        return findAlreadySent(request)
                                        .map(existing -> alreadySentResult(existing, request))
                                        .orElseThrow(() -> clientRequestConflict(request));
                }
        }

        /**
         * Sem cycleId vale a safra ativa (web). Com ele, a safra precisa ser do talhão (a posse do
         * talhão já foi checada na facade; ciclo de outro talhão é "não encontrado") e a data da visita
         * precisa caber no período dela, para a visita feita segunda e enviada quarta não cair na safra
         * errada (F8).
         */
        private Cycle resolveCycle(CreateVisitDomainRequest request) {
                if (request.cycleId() == null) {
                        return cycleFindPort.findActiveByFieldId(request.fieldId())
                                        .orElseThrow(() -> new VisitBusinessException(
                                                        VisitErrorCode.VISIT_NO_ACTIVE_CYCLE,
                                                        "Nenhum ciclo ativo para o talhão: fieldId=" + request.fieldId()));
                }
                Cycle cycle = cycleFindPort.findById(request.cycleId())
                                .filter(found -> request.fieldId().equals(found.getFieldId()))
                                .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                                                "Ciclo não encontrado neste talhão", request.cycleId()));
                boolean beforeStart = cycle.getStartDate() != null && request.date().isBefore(cycle.getStartDate());
                boolean afterEnd = cycle.getEndDate() != null && request.date().isAfter(cycle.getEndDate());
                if (beforeStart || afterEnd) {
                        throw new VisitBusinessException(VisitErrorCode.VISIT_DATE_OUTSIDE_CYCLE,
                                        "Data da visita fora do período da safra: cycleId=" + cycle.getId());
                }
                return cycle;
        }

        private Optional<Visit> findAlreadySent(CreateVisitDomainRequest request) {
                return visitFindPort.findByUsuarioIdAndClientRequestId(request.usuarioId(), request.clientRequestId());
        }

        private CreateVisitResult alreadySentResult(Visit existing, CreateVisitDomainRequest request) {
                if (!existing.isFromField(request.fieldId())) {
                        throw clientRequestConflict(request);
                }
                log.info("Envio repetido: devolvendo a visita existente id={}", existing.getId());
                return new CreateVisitResult(existing, false);
        }

        /** UUID já gasto por visita de outro talhão ou por visita excluída (a constraint o mantém preso). */
        private VisitBusinessException clientRequestConflict(CreateVisitDomainRequest request) {
                return new VisitBusinessException(VisitErrorCode.VISIT_CLIENT_REQUEST_ID_CONFLICT,
                                "clientRequestId já usado por outra visita: " + request.clientRequestId());
        }
}
