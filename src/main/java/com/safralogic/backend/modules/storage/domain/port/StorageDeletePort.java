package com.safralogic.backend.modules.storage.domain.port;

/**
 * Port de exclusão de arquivos no storage.
 * Use o objectKey salvo no banco para remover o arquivo do MinIO.
 */
public interface StorageDeletePort {

    /**
     * Remove um arquivo do MinIO.
     *
     * @param objectKey caminho do arquivo no bucket (ex: "fotos/21-03-2026-1.jpg")
     */
    void delete(String objectKey);
}
