package com.safralogic.backend.shared.infrastructure.storage;

import java.io.InputStream;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.shared.config.minio.MinioProperties;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class MinioStorageService {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    /**
     * Faz o upload de um arquivo para o MinIO.
     *
     * @return URL simulada ou nome do arquivo salvo.
     */
    public String upload(MultipartFile file) {
        try {
            // Gera um nome único para evitar sobrescrever arquivos
            // voltar aqui e melhorar essa geração de nome, para pegar o nome do talhao, que
            // foi colocado a foto para uploud.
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
            throw new RuntimeException("Falha ao salvar arquivo no MinIO: " + e.getMessage());
        }
    }

    /**
     * Extrai o objectKey de uma URL completa do MinIO ou retorna o valor se já for um objectKey.
     * Compatível com dados antigos que armazenam URLs completas.
     */
    public String extractObjectKey(String value) {
        if (value == null || value.isBlank()) return value;
        if (value.contains("://")) {
            int lastSlash = value.lastIndexOf('/');
            if (lastSlash >= 0 && lastSlash < value.length() - 1) {
                return value.substring(lastSlash + 1);
            }
        }
        return value;
    }

    /**
     * Busca um objeto do MinIO como InputStream.
     *
     * @param objectKey nome do arquivo no bucket
     * @return InputStream com o conteúdo do objeto
     */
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
            throw new RuntimeException("Falha ao buscar arquivo do MinIO: " + objectKey, e);
        }
    }

    /**
     * Remove um objeto do MinIO.
     *
     * @param objectKey nome do arquivo no bucket
     */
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
            throw new RuntimeException("Falha ao remover arquivo do MinIO: " + objectKey, e);
        }
    }
}
