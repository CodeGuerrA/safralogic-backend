package com.safralogic.backend.modules.storage.infrastructure.minio.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração do cliente S3 (SDK do MinIO) que fala com o SeaweedFS.
 * Cria o bean {@link MinioClient} com as propriedades "minio.*" do application.properties
 * e confere o bucket ao subir. No compose o bucket é criado antes pelo seaweedfs-init, porque a credencial
 * da API só lê, grava e lista; a criação aqui só tem efeito onde a credencial puder criar (ambiente local).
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

    /**
     * Verifica se o bucket existe e cria caso não exista. Executado uma vez na inicialização.
     *
     * <p>Não derruba a subida (o resto do sistema não depende do storage), mas a falha vai para o log com o
     * bucket, o endereço e a consequência: sem o bucket, todo upload e download falha até corrigir.
     */
    void createBucketIfNotExists(MinioClient client) {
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
            log.error("MinIO indisponível ou bucket '{}' não verificado em {}: todo upload e download de arquivos "
                    + "vai falhar até isto ser corrigido.", minioProperties.bucketName(), minioProperties.url(), e);
        }
    }
}
