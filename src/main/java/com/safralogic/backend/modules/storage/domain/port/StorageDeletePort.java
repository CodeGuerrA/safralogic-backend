package com.safralogic.backend.modules.storage.domain.port;

/**
 * Port de exclusão de arquivos no storage.
 * Use o objectKey salvo no banco para remover o arquivo do storage.
 */
public interface StorageDeletePort {

    /**
     * Remove um arquivo do storage.
     *
     * @param objectKey caminho do arquivo no bucket (ex: "fotos-21-03-2026-3f2a...-9c1e.jpg")
     */
    void delete(String objectKey);
}
