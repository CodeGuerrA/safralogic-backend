package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.config.minio.MinioProperties;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

@ExtendWith(MockitoExtension.class)
class UploadVisitPhotoServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;
    @Mock private MinioStorageService minioStorageService;
    @Mock private MinioProperties minioProperties;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private UploadVisitPhotoService service;

    @Test
    void should_upload_photo_and_append_url_to_fotos() throws Exception {
        Visit visit = Visit.builder().id(1L).fotos("[]").build();
        MultipartFile file = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", new byte[]{1, 2, 3});

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(minioStorageService.upload(file)).thenReturn("uuid-foto.jpg");
        when(minioProperties.url()).thenReturn("http://minio:9000");
        when(minioProperties.bucketName()).thenReturn("safralogic");
        when(objectMapper.readValue(eq("[]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(new java.util.ArrayList<>());
        when(objectMapper.writeValueAsString(any())).thenReturn("[\"http://minio:9000/safralogic/uuid-foto.jpg\"]");
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(1L, file);

        assertThat(result.getFotos()).contains("uuid-foto.jpg");
        verify(minioStorageService).upload(file);
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        MultipartFile file = new MockMultipartFile("foto", new byte[]{});
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L, file));
    }
}
