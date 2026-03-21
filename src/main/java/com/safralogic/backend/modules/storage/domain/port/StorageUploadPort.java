package com.safralogic.backend.modules.storage.domain.port;

/**
 * Port de upload de arquivos no storage.
 *
 * O objectKey deve ser gerado sempre via {@link com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils}
 * antes de chamar este método.
 * Retorna o próprio objectKey, que deve ser persistido no banco para recuperação futura.
 */
public interface StorageUploadPort {

    /**
     * Salva um arquivo no MinIO.
     *
     * @param content     bytes do arquivo (PDF, imagem, etc.)
     * @param contentType MIME type do arquivo (ex: "application/pdf", "image/jpeg")
     * @param objectKey   caminho do arquivo no bucket (gerado por ObjectKeyUtils)
     * @return o objectKey salvo
     */
    String upload(byte[] content, String contentType, String objectKey);
}
