package com.safralogic.backend.modules.storage.infrastructure.minio.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de conexão com o storage S3 (SeaweedFS), lidas do application.properties sob o
 * prefixo "minio" (o nome vem do SDK usado).
 *
 * Exemplo no application.properties (as chaves reais vêm de variável de ambiente):
 * minio.url=http://localhost:9010
 * minio.access-key=<chave>
 * minio.secret-key=<segredo>
 * minio.bucket-name=safralogic
 */
@ConfigurationProperties(prefix = "minio")
public record MinioProperties(
        String url,
        String accessKey,
        String secretKey,
        String bucketName
) {
}
