package com.safralogic.backend.modules.visit.application.facade;

import java.time.LocalDate;
import java.io.InputStream;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/**
 * Entrada do módulo de visitas. Toda operação confere a posse do talhão (SEC-02):
 * outro usuário recebe "não encontrado" e nada é lido, alterado ou excluído.
 */
public interface VisitModuleFacade {
    CreateVisitResult createVisit(CreateVisitDomainRequest request);
    Visit finalizeVisit(FinalizeVisitDomainRequest request, String userId);
    Visit findById(Long id, String userId);
    Page<Visit> listByField(Long fieldId, Pageable pageable, String userId);
    /** Todas as visitas do usuário; {@code fieldId}, {@code from} e {@code to} são filtros opcionais. */
    Page<Visit> listByOwner(String userId, Long fieldId, LocalDate from, LocalDate to, Pageable pageable);
    Page<Visit> listByCycle(Long cycleId, Pageable pageable, String userId);
    Visit updateVisit(UpdateVisitDomainRequest request, String usuarioId);
    void deleteVisit(Long id, String userId);
    /** Foto com identificador do app: reenviar o mesmo clientPhotoId não duplica a foto. */
    Visit uploadPhoto(Long visitId, MultipartFile file, UUID clientPhotoId, String userId);
    InputStream getPhoto(String objectKey, String userId);
}
