package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.transaction.AfterCommit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
// A leitura trava a visita e a gravação acontece na mesma transação: editar, finalizar e enviar foto
// simultâneos não desfazem a gravação um do outro. A conferência de dono continua na fachada, antes daqui.
@Transactional
public class UpdateVisitService {

    private final VisitLockPort lockPort;
    private final VisitSavePort savePort;
    private final VisitDiagnosticItemsResolver diagnosticItemsResolver;
    private final VisitPhotoSyncService photoSyncService;

    public Visit execute(UpdateVisitDomainRequest request, String userId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = lockPort.findByIdForUpdate(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        if (visit.getStatus() == VisitStatus.FINALIZED) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_ALREADY_FINALIZED,
                    "Visita já finalizada não pode ser editada: id=" + request.id());
        }

        visit.update(
                request.title(),
                request.diagnosis(),
                request.activities(),
                request.nextSteps());

        if (request.diagnosticItems() != null) {
            visit.setDiagnosticItems(diagnosticItemsResolver.resolve(request.diagnosticItems(), userId));
        }

        List<String> removedPhotoKeys = request.photos() != null
                ? photoSyncService.sync(visit, request.photos())
                : List.of();

        // Só os itens podem ter mudado: sem isto o updated_at ficaria parado (F10 do estudo de offline).
        visit.touch(nowDateTime());

        Visit saved = savePort.save(visit);
        // Só depois do commit: gravação recusada (412) ou transação desfeita deixam as fotos no storage, e a
        // visita não fica travada enquanto o storage responde.
        AfterCommit.run(() -> photoSyncService.deleteFromStorage(removedPhotoKeys));
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }
}
