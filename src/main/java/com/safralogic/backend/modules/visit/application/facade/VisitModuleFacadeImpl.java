package com.safralogic.backend.modules.visit.application.facade;

import java.io.InputStream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.visit.application.service.*;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitModuleFacadeImpl implements VisitModuleFacade {

    private final CreateVisitService createVisitService;
    private final ListVisitsByCycleService listVisitsByCycleService;
    private final FinalizeVisitService finalizeVisitService;
    private final FindVisitService findVisitService;
    private final ListVisitsService listVisitsService;
    private final UpdateVisitService updateVisitService;
    private final DeleteVisitService deleteVisitService;
    private final UploadVisitPhotoService uploadVisitPhotoService;
    private final GetVisitPhotoService getVisitPhotoService;

    @Override
    public Visit createVisit(CreateVisitDomainRequest request) {
        log.info("Facade: criando visita. fieldId={}", request.fieldId());
        return createVisitService.execute(request);
    }

    @Override
    public Visit finalizeVisit(FinalizeVisitDomainRequest request) {
        log.info("Facade: finalizando visita. id={}", request.visitId());
        return finalizeVisitService.execute(request);
    }

    @Override
    public Visit findById(Long id) {
        log.debug("Facade: buscando visita. id={}", id);
        return findVisitService.execute(id);
    }

    @Override
    public Page<Visit> listByField(Long fieldId, Pageable pageable) {
        log.debug("Facade: listando visitas. fieldId={}", fieldId);
        return listVisitsService.execute(fieldId, pageable);
    }

    @Override
    public Page<Visit> listByCycle(Long cycleId, Pageable pageable) {
        log.debug("Facade: listando visitas do ciclo. cycleId={}", cycleId);
        return listVisitsByCycleService.execute(cycleId, pageable);
    }

    @Override
    public Visit updateVisit(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Facade: atualizando visita. id={}", request.id());
        return updateVisitService.execute(request, usuarioId);
    }

    @Override
    public void deleteVisit(Long id) {
        log.info("Facade: removendo visita. id={}", id);
        deleteVisitService.execute(id);
    }

    @Override
    public Visit uploadPhoto(Long visitId, MultipartFile file) {
        log.info("Facade: upload de foto. visitId={}", visitId);
        return uploadVisitPhotoService.execute(visitId, file);
    }

    @Override
    public InputStream getPhoto(String objectKey) {
        log.debug("Facade: buscando foto. objectKey={}", objectKey);
        return getVisitPhotoService.execute(objectKey);
    }
}
