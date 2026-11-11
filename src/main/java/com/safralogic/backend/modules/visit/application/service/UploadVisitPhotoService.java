package com.safralogic.backend.modules.visit.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
// A leitura trava a visita e a gravação acontece na mesma transação: dois envios simultâneos não perdem foto.
// O envio ao storage fica dentro da trava (só serializa envios da MESMA visita).
@Transactional
public class UploadVisitPhotoService {

    /** Teto de fotos por visita: cada foto pode ter 10 MB (VisitPhotoValidator) e a lista vive numa coluna só. */
    static final int MAX_PHOTOS_PER_VISIT = 10;

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final StorageUploadPort storageUploadPort;
    private final ObjectMapper objectMapper;
    private final VisitPhotoValidator photoValidator;

    public Visit execute(Long visitId, MultipartFile file) {
        return execute(visitId, file, null);
    }

    /**
     * Com clientPhotoId a chave do objeto é derivada dele e da visita: o reenvio cai na mesma chave e,
     * se a visita já a lista, volta sem subir de novo nem duplicar. Sem ele, cada envio é uma foto nova.
     * A chave leva o id da visita para um UUID repetido nunca alcançar o objeto de outra visita.
     */
    public Visit execute(Long visitId, MultipartFile file, UUID clientPhotoId) {
        log.info("Upload de foto para visita: visitId={}", visitId);

        Visit visit = findPort.findByIdForUpdate(visitId)
                .orElseThrow(() -> new VisitNotFoundException(visitId));

        // Formato pela assinatura dos bytes: a extensão e o tipo guardados são os detectados,
        // nunca os que o cliente declarou (o GET da foto serve o tipo pela extensão da chave).
        VisitPhotoFormat format = photoValidator.validate(file);

        try {
            String fotosJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> fotos = new ArrayList<>(
                    objectMapper.readValue(fotosJson, new TypeReference<List<String>>() {
                    }));

            String objectKey = clientPhotoId == null
                    ? ObjectKeyUtils.generatePhoto(StorageFolder.PHOTOS, "foto." + format.getExtension())
                    : StorageFolder.PHOTOS.prefix() + "v" + visitId + "-" + clientPhotoId + "." + format.getExtension();
            if (clientPhotoId != null && fotos.contains(objectKey)) {
                log.info("Foto repetida (clientPhotoId): visitId={}, devolvendo a visita como está", visitId);
                return visit;
            }
            if (fotos.size() >= MAX_PHOTOS_PER_VISIT) {
                throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_LIMIT_REACHED,
                        "Visita com o limite de fotos: visitId=" + visitId);
            }
            storageUploadPort.upload(file.getBytes(), format.getMimeType(), objectKey);

            fotos.add(objectKey);
            visit.addFoto(objectMapper.writeValueAsString(fotos));
        } catch (VisitBusinessException refusal) {
            throw refusal;
        } catch (Exception e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED,
                    "Erro ao atualizar lista de fotos da visita", e);
        }

        Visit saved = savePort.save(visit);
        log.info("Foto adicionada à visita: visitId={}", visitId);
        return saved;
    }


}
