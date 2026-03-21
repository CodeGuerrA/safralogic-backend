package com.safralogic.backend.modules.storage.infrastructure.minio.adapter;

import java.io.InputStream;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.storage.infrastructure.minio.config.MinioProperties;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class MinioStorageAdapter implements StorageUploadPort, StorageReadPort, StorageDeletePort {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    @Override
    public String upload(MultipartFile file) {
        try {
            String fileName = UUID.randomUUID() + "-" + file.getOriginalFilename();
            InputStream inputStream = file.getInputStream();

            log.info("Iniciando upload para MinIO: {} ({} bytes)", fileName, file.getSize());

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(minioProperties.bucketName())
                            .object(fileName)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(file.getContentType())
                            .build());

            log.info("Upload concluído com sucesso: {}", fileName);
            return fileName;

        } catch (Exception e) {
            log.error("Erro ao realizar upload para o MinIO", e);
            throw new StorageException("Falha ao salvar arquivo no MinIO: " + e.getMessage(), e);
        }
    }

    @Override
    public InputStream getObject(String objectKey) {
        try {
            log.debug("Buscando objeto do MinIO: {}", objectKey);
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(minioProperties.bucketName())
                            .object(objectKey)
                            .build());
        } catch (Exception e) {
            log.error("Erro ao buscar objeto do MinIO: {}", objectKey, e);
            throw new StorageException("Falha ao buscar arquivo do MinIO: " + objectKey, e);
        }
    }

    @Override
    public void delete(String objectKey) {
        try {
            log.info("Removendo objeto do MinIO: {}", objectKey);
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(minioProperties.bucketName())
                            .object(objectKey)
                            .build());
            log.info("Objeto removido com sucesso: {}", objectKey);
        } catch (Exception e) {
            log.error("Erro ao remover objeto do MinIO: {}", objectKey, e);
            throw new StorageException("Falha ao remover arquivo do MinIO: " + objectKey, e);
        }
    }
}
