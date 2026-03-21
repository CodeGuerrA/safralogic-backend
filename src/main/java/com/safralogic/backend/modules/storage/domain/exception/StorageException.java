package com.safralogic.backend.modules.storage.domain.exception;

/**
 * Exceção lançada quando ocorre qualquer falha de comunicação com o MinIO:
 * upload, leitura ou exclusão de arquivos.
 */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
