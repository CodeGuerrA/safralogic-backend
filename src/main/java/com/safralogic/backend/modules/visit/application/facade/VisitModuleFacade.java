package com.safralogic.backend.modules.visit.application.facade;

import java.io.InputStream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitModuleFacade {
    Visit createVisit(CreateVisitDomainRequest request);
    Visit finalizeVisit(FinalizeVisitDomainRequest request);
    Visit findById(Long id);
    Page<Visit> listByField(Long fieldId, Pageable pageable);
    Page<Visit> listByCycle(Long cycleId, Pageable pageable);
    Visit updateVisit(UpdateVisitDomainRequest request, String usuarioId);
    void deleteVisit(Long id);
    Visit uploadPhoto(Long visitId, MultipartFile file);
    InputStream getPhoto(String objectKey);
}
