package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowTime;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.DuplicateClientRequestException;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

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
        private final FindAgriLibraryPort agriLibraryPort;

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

                Cycle cycle = cycleFindPort.findActiveByFieldId(request.fieldId())
                                .orElseThrow(() -> new VisitBusinessException(VisitErrorCode.VISIT_NO_ACTIVE_CYCLE,
                                                "Nenhum ciclo ativo para o talhão: fieldId=" + request.fieldId()));

                Visit visit = Visit.builder()
                                .fieldId(request.fieldId())
                                .cycleId(cycle.getId())
                                .usuarioId(request.usuarioId())
                                .clientRequestId(request.clientRequestId())
                                .title(request.title())
                                .date(request.date())
                                .horaInicio(nowTime())
                                .diagnostico(request.diagnostico())
                                .atividades(request.atividades())
                                .proximasEtapas(request.proximasEtapas())
                                .status(VisitStatus.OPEN)
                                .build();

                if (request.diagnosticItems() != null) {
                        request.diagnosticItems()
                                        .forEach(item -> agriLibraryPort
                                                        .findByNameAndUserId(item.name(), request.usuarioId())
                                                        .map(library -> VisitDiagnosticItem.builder()
                                                                        .agriLibrary(library)
                                                                        .nivel(item.nivel())
                                                                        .build())
                                                        .ifPresent(visit::addDiagnosticItem));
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
