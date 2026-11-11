package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.validator.VisitPhotoValidator;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

/** Teto de fotos por visita: cada foto pode ter 10 MB e não havia limite de quantidade. */
class UploadVisitPhotoLimitTest {

    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F' };
    private static final int LIMIT = 10;

    private final VisitFindPort findPort = mock(VisitFindPort.class);
    private final VisitSavePort savePort = mock(VisitSavePort.class);
    private final StorageUploadPort storage = mock(StorageUploadPort.class);
    private UploadVisitPhotoService service;
    private Visit stored;

    @BeforeEach
    void setUp() {
        service = new UploadVisitPhotoService(findPort, savePort, storage, new ObjectMapper(),
                new VisitPhotoValidator());
        when(findPort.findByIdForUpdate(9L)).thenAnswer(inv -> Optional.of(stored));
        when(savePort.save(any())).thenAnswer(inv -> stored = inv.getArgument(0));
    }

    private static String photosJson(int count, String... extraKeys) {
        return Stream.concat(
                IntStream.range(0, count).mapToObj(i -> "fotos-old-" + i + ".jpg"),
                Arrays.stream(extraKeys))
                .map(key -> "\"" + key + "\"")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "foto.jpg", "image/jpeg", JPEG);
    }

    @Test
    void visitWithTheLimitReached_refusesAnotherPhotoBeforeUploading() {
        stored = Visit.builder().id(9L).fotos(photosJson(LIMIT)).build();

        assertThatThrownBy(() -> service.execute(9L, file()))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_PHOTO_LIMIT_REACHED);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });

        verify(storage, never()).upload(any(byte[].class), anyString(), anyString());
        verify(savePort, never()).save(any());
    }

    @Test
    void visitJustBelowTheLimit_stillAcceptsThePhoto() throws Exception {
        stored = Visit.builder().id(9L).fotos(photosJson(LIMIT - 1)).build();

        Visit result = service.execute(9L, file());

        assertThat(new ObjectMapper().readValue(result.getFotos(), String[].class)).hasSize(LIMIT);
        verify(storage).upload(any(byte[].class), anyString(), anyString());
    }

    @Test
    void resendOfAPhotoTheVisitAlreadyHas_atTheLimit_returnsTheVisitInsteadOfFailing() {
        UUID photoId = UUID.randomUUID();
        stored = Visit.builder().id(9L).fotos(photosJson(LIMIT - 1, "fotos-v9-" + photoId + ".jpg")).build();

        Visit result = service.execute(9L, file(), photoId);

        assertThat(result).isSameAs(stored);
        verify(storage, never()).upload(any(byte[].class), anyString(), anyString());
    }
}
