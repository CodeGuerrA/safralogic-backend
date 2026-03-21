package com.safralogic.backend.modules.storage.infrastructure.minio.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração do cliente MinIO.
 * Cria o bean {@link MinioClient} com as credenciais do application.yml
 * e garante que o bucket existe ao subir a aplicação (cria automaticamente se não existir).
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class MinioConfig {

    private final MinioProperties minioProperties;

    @Bean
    public MinioClient minioClient() {
        MinioClient client = MinioClient.builder()
                .endpoint(minioProperties.url())
                .credentials(minioProperties.accessKey(), minioProperties.secretKey())
                .build();

        createBucketIfNotExists(client);

        return client;
    }

    /** Verifica se o bucket existe e cria caso não exista. Executado uma vez na inicialização. */
    private void createBucketIfNotExists(MinioClient client) {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder()
                    .bucket(minioProperties.bucketName())
                    .build());

            if (!exists) {
                log.info("Criando bucket MinIO: {}", minioProperties.bucketName());
                client.makeBucket(MakeBucketArgs.builder()
                        .bucket(minioProperties.bucketName())
                        .build());
                log.info("Bucket criado com sucesso.");
            }
        } catch (Exception e) {
            log.error("Erro ao verificar/criar bucket no MinIO", e);
        }
    }
}
