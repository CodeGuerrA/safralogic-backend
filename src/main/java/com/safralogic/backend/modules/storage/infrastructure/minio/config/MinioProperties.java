package com.safralogic.backend.modules.storage.infrastructure.minio.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de conexão com o MinIO, lidas do application.yml sob o prefixo "minio".
 *
 * Exemplo no application.yml:
 * minio:
 *   url: http://localhost:9000
 *   access-key: minioadmin
 *   secret-key: minioadmin
 *   bucket-name: safralogic
 */
@ConfigurationProperties(prefix = "minio")
public record MinioProperties(
        String url,
        String accessKey,
        String secretKey,
        String bucketName
) {
}
