package com.safralogic.backend.modules.storage.domain.port;

import java.io.InputStream;

/**
 * Port de leitura de arquivos no storage.
 * Use o objectKey retornado pelo upload (salvo no banco) para recuperar o arquivo.
 */
public interface StorageReadPort {

    /**
     * Busca um arquivo do storage como stream de bytes.
     *
     * @param objectKey caminho do arquivo no bucket (ex: "fotos/21-03-2026-1.jpg")
     * @return stream com o conteúdo do arquivo
     */
    InputStream getObject(String objectKey);
}
