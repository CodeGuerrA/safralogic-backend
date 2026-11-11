package com.safralogic.backend.modules.storage.infrastructure.minio.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * O objeto pedido não existe no storage (apagado, ou a linha do banco aponta para uma chave que nunca foi
 * gravada): para quem pediu é "não encontrado" (404), não falha do servidor. A chave fica só no log.
 */
public class StorageObjectNotFoundException extends BusinessException {

    public StorageObjectNotFoundException(String objectKey, Throwable cause) {
        super("storage.object-not-found", "Objeto não encontrado no storage: " + objectKey, cause,
                HttpStatus.NOT_FOUND);
    }
}
