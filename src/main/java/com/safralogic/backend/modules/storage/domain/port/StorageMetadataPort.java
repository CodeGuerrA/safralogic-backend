package com.safralogic.backend.modules.storage.domain.port;

/** Metadados de um arquivo no storage, sem baixar o conteúdo. */
public interface StorageMetadataPort {

    /** Tamanho do arquivo em bytes. */
    long sizeOf(String objectKey);
}
