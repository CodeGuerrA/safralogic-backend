package com.safralogic.backend.modules.visit.application.facade;

import java.time.LocalDate;
import java.io.InputStream;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.visit.application.service.*;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.visit.application.service.VisitAccessGuard;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitModuleFacadeImpl implements VisitModuleFacade {

    private final VisitAccessGuard guard;
    private final CreateVisitService createVisitService;
    private final ListVisitsByCycleService listVisitsByCycleService;
    private final FinalizeVisitService finalizeVisitService;
    private final ReopenVisitService reopenVisitService;
    private final ListVisitsService listVisitsService;
    private final ListOwnerVisitsService listOwnerVisitsService;
    private final UpdateVisitService updateVisitService;
    private final DeleteVisitService deleteVisitService;
    private final UploadVisitPhotoService uploadVisitPhotoService;
    private final GetVisitPhotoService getVisitPhotoService;

    @Override
    public CreateVisitResult createVisit(CreateVisitDomainRequest request) {
        guard.requireOwnedField(request.fieldId(), request.userId());
        if (request.cycleId() != null) {
            guard.requireOwnedCycle(request.cycleId(), request.userId()); // safra de outra conta: "não encontrada"
        }
        log.info("Facade: criando visita. fieldId={}", request.fieldId());
        return createVisitService.execute(request);
    }

    @Override
    public Visit finalizeVisit(FinalizeVisitDomainRequest request, String userId) {
        Visit visit = guard.requireOwned(request.visitId(), userId);
        // Só a finalização que grava é escrita: o reenvio de uma visita já finalizada segue respondendo.
        if (visit.getStatus() != VisitStatus.FINALIZED) {
            guard.requireWritableCycle(visit.getCycleId(), userId);
        }
        log.info("Facade: finalizando visita. id={}", request.visitId());
        return finalizeVisitService.execute(request);
    }

    @Override
    public Visit reopenVisit(Long visitId, String userId) {
        Visit visit = guard.requireOwned(visitId, userId);
        guard.requireWritableCycle(visit.getCycleId(), userId);
        log.info("Facade: reabrindo visita. id={}", visitId);
        return reopenVisitService.execute(visitId);
    }

    @Override
    public Visit findById(Long id, String userId) {
        log.debug("Facade: buscando visita. id={}", id);
        return guard.requireOwned(id, userId);
    }

    @Override
    public Page<Visit> listByField(Long fieldId, Pageable pageable, String userId) {
        guard.requireOwnedField(fieldId, userId);
        log.debug("Facade: listando visitas. fieldId={}", fieldId);
        return listVisitsService.execute(fieldId, pageable);
    }

    @Override
    public Page<Visit> listByOwner(String userId, Long fieldId, LocalDate from, LocalDate to, Pageable pageable) {
        if (fieldId != null) {
            guard.requireOwnedField(fieldId, userId); // talhão de outro usuário: 404, como nas demais rotas
        }
        log.debug("Facade: listando visitas do usuário. fieldId={}", fieldId);
        return listOwnerVisitsService.execute(userId, fieldId, from, to, pageable);
    }

    @Override
    public Page<Visit> listByCycle(Long cycleId, Pageable pageable, String userId) {
        guard.requireOwnedCycle(cycleId, userId);
        log.debug("Facade: listando visitas do ciclo. cycleId={}", cycleId);
        return listVisitsByCycleService.execute(cycleId, pageable);
    }

    @Override
    public Visit updateVisit(UpdateVisitDomainRequest request, String userId) {
        Visit visit = guard.requireOwned(request.id(), userId);
        guard.requireWritableCycle(visit.getCycleId(), userId);
        log.info("Facade: atualizando visita. id={}", request.id());
        return updateVisitService.execute(request, userId);
    }

    @Override
    public void deleteVisit(Long id, String userId) {
        Visit visit = guard.requireOwned(id, userId);
        guard.requireWritableCycle(visit.getCycleId(), userId);
        log.info("Facade: removendo visita. id={}", id);
        deleteVisitService.execute(id);
    }

    @Override
    public Visit uploadPhoto(Long visitId, byte[] content, UUID clientPhotoId, String userId) {
        Visit visit = guard.requireOwned(visitId, userId);
        guard.requireWritableCycle(visit.getCycleId(), userId);
        log.info("Facade: upload de foto. visitId={}", visitId);
        return uploadVisitPhotoService.execute(visitId, content, clientPhotoId);
    }

    @Override
    public InputStream getPhoto(String objectKey, String userId) {
        guard.requireOwnedPhoto(objectKey, userId);
        log.debug("Facade: buscando foto. objectKey={}", objectKey);
        return getVisitPhotoService.execute(objectKey);
    }
}
