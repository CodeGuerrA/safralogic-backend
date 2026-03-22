package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowTime;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateVisitService {

        private final VisitSavePort savePort;
        private final FieldFindPort fieldFindPort;
        private final CycleFindPort cycleFindPort;
        private final FindAgriLibraryPort agriLibraryPort;

        public Visit execute(CreateVisitDomainRequest request) {
                log.info("Criando visita: fieldId={}, usuarioId={}", request.fieldId(), request.usuarioId());

                fieldFindPort.findById(request.fieldId())
                                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                                                "Talhão não encontrado", request.fieldId()));

                Cycle cycle = cycleFindPort.findActiveByFieldId(request.fieldId())
                                .orElseThrow(() -> new VisitBusinessException(VisitErrorCode.VISIT_NO_ACTIVE_CYCLE,
                                                "Nenhum ciclo ativo para o talhão: fieldId=" + request.fieldId()));

                Visit visit = Visit.builder()
                                .fieldId(request.fieldId())
                                .cycleId(cycle.getId())
                                .usuarioId(request.usuarioId())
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

                Visit saved = savePort.save(visit);
                log.info("Visita criada: id={}, fieldId={}", saved.getId(), saved.getFieldId());
                return saved;
        }
}
