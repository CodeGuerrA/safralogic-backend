package com.safralogic.backend.modules.storage.infrastructure.s3.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de conexão com o storage S3 (SeaweedFS), lidas do application.properties sob o
 * prefixo "storage". As variáveis de ambiente continuam MINIO_*, para não mudar o .env de quem já sobe o sistema.
 *
 * Exemplo no application.properties (as chaves reais vêm de variável de ambiente):
 * storage.url=http://localhost:9010
 * storage.access-key=<chave>
 * storage.secret-key=<segredo>
 * storage.bucket-name=safralogic
 */
@ConfigurationProperties(prefix = "storage")
public record S3StorageProperties(
        String url,
        String accessKey,
        String secretKey,
        String bucketName
) {
}
