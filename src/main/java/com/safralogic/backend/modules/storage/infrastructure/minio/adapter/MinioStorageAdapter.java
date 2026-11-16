package com.safralogic.backend.modules.storage.infrastructure.minio.adapter;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.infrastructure.minio.exception.StorageObjectNotFoundException;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;
import com.safralogic.backend.modules.storage.domain.port.StorageMetadataPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.storage.infrastructure.minio.config.MinioProperties;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de storage que implementa upload, leitura e exclusão de arquivos (SeaweedFS, pelo SDK S3 do MinIO).
 *
 * É a única classe do projeto que conhece o SDK do MinIO.
 * Todos os outros módulos se comunicam com o storage exclusivamente pelos ports:
 * {@link StorageUploadPort}, {@link StorageReadPort} e {@link StorageDeletePort}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MinioStorageAdapter implements StorageUploadPort, StorageReadPort, StorageDeletePort, StorageMetadataPort {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    @Override
    public InputStream getObject(String objectKey) {
        try {
            log.debug("Buscando objeto do MinIO: {}", objectKey);
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(minioProperties.bucketName())
                            .object(objectKey)
                            .build());
        } catch (ErrorResponseException e) {
            if (isMissingObject(e)) {
                log.warn("Objeto não existe no MinIO: {}", objectKey);
                throw new StorageObjectNotFoundException(objectKey, e);
            }
            log.error("Erro ao buscar objeto do MinIO: {}", objectKey, e);
            throw new StorageException("Falha ao buscar arquivo do MinIO: " + objectKey, e);
        } catch (Exception e) {
            log.error("Erro ao buscar objeto do MinIO: {}", objectKey, e);
            throw new StorageException("Falha ao buscar arquivo do MinIO: " + objectKey, e);
        }
    }

    @Override
    public long sizeOf(String objectKey) {
        try {
            return minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(minioProperties.bucketName())
                            .object(objectKey)
                            .build())
                    .size();
        } catch (ErrorResponseException e) {
            if (isMissingObject(e)) {
                throw new StorageObjectNotFoundException(objectKey, e);
            }
            throw new StorageException("Falha ao consultar arquivo no MinIO: " + objectKey, e);
        } catch (Exception e) {
            throw new StorageException("Falha ao consultar arquivo no MinIO: " + objectKey, e);
        }
    }

    private static boolean isMissingObject(ErrorResponseException e) {
        String code = e.errorResponse() == null ? null : e.errorResponse().code();
        return "NoSuchKey".equals(code) || "NoSuchObject".equals(code);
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

    @Override
    public String upload(byte[] content, String contentType, String objectKey) {
        try {
            log.info("Iniciando upload para MinIO: {} ({} bytes)", objectKey, content.length);

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(minioProperties.bucketName())
                            .object(objectKey)
                            .stream(new ByteArrayInputStream(content), content.length, -1)
                            .contentType(contentType)
                            .build());

            log.info("Upload concluído com sucesso: {}", objectKey);
            return objectKey;

        } catch (Exception e) {
            log.error("Erro ao realizar upload para o MinIO", e);
            throw new StorageException("Falha ao salvar arquivo no MinIO: " + e.getMessage(), e);
        }
    }
}
