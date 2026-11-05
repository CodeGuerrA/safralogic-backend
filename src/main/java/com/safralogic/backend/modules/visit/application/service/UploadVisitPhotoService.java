package com.safralogic.backend.modules.visit.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;
import com.safralogic.backend.modules.storage.domain.util.StorageFolder;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.application.validator.VisitPhotoValidator;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitPhotoFormat;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UploadVisitPhotoService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final StorageUploadPort storageUploadPort;
    private final ObjectMapper objectMapper;
    private final VisitPhotoValidator photoValidator;

    public Visit execute(Long visitId, MultipartFile file) {
        log.info("Upload de foto para visita: visitId={}", visitId);

        Visit visit = findPort.findById(visitId)
                .orElseThrow(() -> new VisitNotFoundException(visitId));

        // Formato pela assinatura dos bytes: a extensão e o tipo guardados são os detectados,
        // nunca os que o cliente declarou (o GET da foto serve o tipo pela extensão da chave).
        VisitPhotoFormat format = photoValidator.validate(file);

        try {
            String fotosJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> fotos = new ArrayList<>(
                    objectMapper.readValue(fotosJson, new TypeReference<List<String>>() {
                    }));

            String objectKey = ObjectKeyUtils.generatePhoto(StorageFolder.FOTOS, "foto." + format.getExtension());
            storageUploadPort.upload(file.getBytes(), format.getMimeType(), objectKey);

            fotos.add(objectKey);
            visit.addFoto(objectMapper.writeValueAsString(fotos));
        } catch (Exception e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED,
                    "Erro ao atualizar lista de fotos da visita", e);
        }

        Visit saved = savePort.save(visit);
        log.info("Foto adicionada à visita: visitId={}", visitId);
        return saved;
    }


}
