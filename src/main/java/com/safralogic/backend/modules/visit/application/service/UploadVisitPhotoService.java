package com.safralogic.backend.modules.visit.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.config.minio.MinioProperties;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UploadVisitPhotoService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final MinioStorageService minioStorageService;
    private final MinioProperties minioProperties;
    private final ObjectMapper objectMapper;

    public Visit execute(Long visitId, MultipartFile file) {
        log.info("Upload de foto para visita: visitId={}", visitId);

        Visit visit = findPort.findById(visitId)
                .orElseThrow(() -> new VisitNotFoundException(visitId));

        String fileName = minioStorageService.upload(file);
        String url = minioProperties.url() + "/" + minioProperties.bucketName() + "/" + fileName;

        try {
            String fotosJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> fotos = objectMapper.readValue(fotosJson, new TypeReference<List<String>>() {});
            fotos.add(url);
            visit.setFotos(objectMapper.writeValueAsString(fotos));
        } catch (Exception e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED,
                    "Erro ao atualizar lista de fotos da visita", e);
        }

        Visit saved = savePort.save(visit);
        log.info("Foto adicionada à visita: visitId={}, url={}", visitId, url);
        return saved;
    }
}
