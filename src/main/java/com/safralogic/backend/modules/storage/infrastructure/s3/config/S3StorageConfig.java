package com.safralogic.backend.modules.storage.infrastructure.s3.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração do cliente S3 (SDK do MinIO) que fala com o SeaweedFS.
 * Cria o bean {@link MinioClient} com as propriedades "storage.*" do application.properties
 * e confere o bucket ao subir. No compose o bucket é criado antes pelo seaweedfs-init, porque a credencial
 * da API só lê, grava e lista; a criação aqui só tem efeito onde a credencial puder criar (ambiente local).
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class S3StorageConfig {

    private final S3StorageProperties storageProperties;

    @Bean
    public MinioClient s3Client() {
        MinioClient client = MinioClient.builder()
                .endpoint(storageProperties.url())
                .credentials(storageProperties.accessKey(), storageProperties.secretKey())
                .build();

        createBucketIfNotExists(client);

        return client;
    }

    /**
     * Verifica se o bucket existe e cria caso não exista. Executado uma vez na inicialização.
     *
     * <p>Não derruba a subida (o resto do sistema não depende do storage), mas a falha vai para o log com o
     * bucket, o endereço e a consequência: sem o bucket, todo upload e download falha até corrigir.
     */
    void createBucketIfNotExists(MinioClient client) {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder()
                    .bucket(storageProperties.bucketName())
                    .build());

            if (!exists) {
                log.info("Criando bucket no storage: {}", storageProperties.bucketName());
                client.makeBucket(MakeBucketArgs.builder()
                        .bucket(storageProperties.bucketName())
                        .build());
                log.info("Bucket criado com sucesso.");
            }
        } catch (Exception e) {
            log.error("Storage indisponível ou bucket '{}' não verificado em {}: todo upload e download de arquivos "
                    + "vai falhar até isto ser corrigido.", storageProperties.bucketName(), storageProperties.url(), e);
        }
    }
}
