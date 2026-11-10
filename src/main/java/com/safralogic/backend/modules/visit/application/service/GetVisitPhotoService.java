package com.safralogic.backend.modules.visit.application.service;

import java.io.InputStream;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;

import io.minio.errors.ErrorResponseException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class GetVisitPhotoService {

    private final StorageReadPort storageReadPort;

    public InputStream execute(String objectKey) {
        log.debug("Buscando foto: objectKey={}", objectKey);
        try {
            return storageReadPort.getObject(objectKey);
        } catch (StorageException e) {
            if (isMissingObject(e)) {
                log.warn("Foto ausente no storage: objectKey={}", objectKey);
                throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_NOT_FOUND,
                        "Foto não encontrada no storage: " + objectKey, e);
            }
            log.error("Falha do storage ao ler a foto: objectKey={}", objectKey, e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Falha do storage ao ler a foto: " + objectKey, e);
        }
    }

    /** O adapter embrulha o erro do MinIO; o código NoSuchKey/NoSuchObject diz que o objeto não existe. */
    private static boolean isMissingObject(StorageException e) {
        return e.getCause() instanceof ErrorResponseException minioError
                && minioError.errorResponse() != null
                && ("NoSuchKey".equals(minioError.errorResponse().code())
                        || "NoSuchObject".equals(minioError.errorResponse().code()));
    }
}
