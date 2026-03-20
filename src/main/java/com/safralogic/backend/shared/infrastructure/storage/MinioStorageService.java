package com.safralogic.backend.shared.infrastructure.storage;

import java.io.InputStream;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.shared.config.minio.MinioProperties;

import io.minio.MinioClient;
import io.minio.PutObjectArgs;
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
}
