package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.visit.application.validator.VisitPhotoValidator;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

/**
 * clientPhotoId: o reenvio da mesma foto não a duplica na visita (risco da §2.3, item 8). Usa o
 * ObjectMapper real, porque o que importa é o conteúdo final da lista de fotos.
 */
class UploadVisitPhotoClientPhotoIdTest {

    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F' };

    private final VisitFindPort findPort = mock(VisitFindPort.class);
    private final VisitSavePort savePort = mock(VisitSavePort.class);
    private final StorageUploadPort storage = mock(StorageUploadPort.class);
    private UploadVisitPhotoService service;
    private Visit stored;

    @BeforeEach
    void setUp() {
        service = new UploadVisitPhotoService(findPort, savePort, storage, new ObjectMapper(),
                new VisitPhotoValidator());
        stored = Visit.builder().id(9L).fotos("[]").build();
        when(findPort.findByIdForUpdate(9L)).thenAnswer(inv -> Optional.of(stored));
        when(savePort.save(any())).thenAnswer(inv -> stored = inv.getArgument(0));
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "foto.jpg", "image/jpeg", JPEG);
    }

    @Test
    void sameClientPhotoIdTwice_storesOnePhotoAndUploadsOnce() throws Exception {
        UUID photoId = UUID.randomUUID();

        service.execute(9L, file(), photoId);
        Visit second = service.execute(9L, file(), photoId);

        assertThat(new ObjectMapper().readValue(second.getFotos(), String[].class)).hasSize(1);
        verify(storage, times(1)).upload(any(byte[].class), anyString(), anyString());
    }

    @Test
    void anotherPhotoAddedByTheWebInTheMiddle_doesNotMakeTheAppSkipItsOwn() throws Exception {
        UUID photoId = UUID.randomUUID();
        service.execute(9L, file(), null); // foto do web, sem chave

        Visit result = service.execute(9L, file(), photoId);

        assertThat(result.getFotos()).contains(photoId.toString());
        assertThat(new ObjectMapper().readValue(result.getFotos(), String[].class)).hasSize(2);
    }

    @Test
    void theObjectKeyCarriesTheVisitId_soAnotherVisitCannotReachTheSameObject() throws Exception {
        UUID photoId = UUID.randomUUID();

        Visit result = service.execute(9L, file(), photoId);

        assertThat(result.getFotos()).contains("v9-" + photoId);
    }

    @Test
    void withoutClientPhotoId_everyUploadIsANewPhoto() throws Exception {
        service.execute(9L, file(), null);
        Visit second = service.execute(9L, file(), null);

        assertThat(new ObjectMapper().readValue(second.getFotos(), String[].class)).hasSize(2);
        verify(storage, times(2)).upload(any(byte[].class), anyString(), anyString());
    }
}
