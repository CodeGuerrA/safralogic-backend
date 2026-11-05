package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final VisitDiagnosticItemsResolver diagnosticItemsResolver;
    private final VisitPhotoSyncService photoSyncService;

    public Visit execute(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = findPort.findById(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        if (visit.getStatus() == VisitStatus.FINALIZED) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_ALREADY_FINALIZED,
                    "Visita já finalizada não pode ser editada: id=" + request.id());
        }

        visit.update(
                request.title(),
                request.diagnostico(),
                request.atividades(),
                request.proximasEtapas());

        if (request.diagnosticItems() != null) {
            visit.setDiagnosticItems(diagnosticItemsResolver.resolve(request.diagnosticItems(), usuarioId));
        }

        if (request.fotos() != null) {
            photoSyncService.sync(visit, request.fotos());
        }

        // Só os itens podem ter mudado: sem isto o updated_at ficaria parado (F10 do estudo de offline).
        visit.touch();

        Visit saved = savePort.save(visit);
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }
}
