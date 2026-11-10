package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;

import io.minio.errors.ErrorResponseException;
import io.minio.messages.ErrorResponse;

/** Foto que não existe no storage é 404; storage fora do ar é erro do servidor, nunca 404. */
@ExtendWith(MockitoExtension.class)
class GetVisitPhotoServiceTest {

    @Mock private StorageReadPort storageReadPort;
    @InjectMocks private GetVisitPhotoService service;

    @Test
    void objectMissingInTheStorage_isPhotoNotFound() {
        ErrorResponse response = mock(ErrorResponse.class);
        when(response.code()).thenReturn("NoSuchKey");
        ErrorResponseException missing = new ErrorResponseException(response, null, null);
        when(storageReadPort.getObject("fotos/a.jpg")).thenThrow(new StorageException("não achou", missing));

        assertThatThrownBy(() -> service.execute("fotos/a.jpg"))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_PHOTO_NOT_FOUND);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                });
    }

    @Test
    void storageFailure_isAServerErrorKeepingTheCause() {
        StorageException down = new StorageException("minio fora do ar", new RuntimeException("connection refused"));
        when(storageReadPort.getObject("fotos/a.jpg")).thenThrow(down);

        assertThatThrownBy(() -> service.execute("fotos/a.jpg"))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_READ_FAILED);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                    assertThat(e.getCause()).isSameAs(down);
                });
    }

    @Test
    void existingObject_isReturned() {
        InputStream stream = new ByteArrayInputStream(new byte[] { 1 });
        when(storageReadPort.getObject("fotos/a.jpg")).thenReturn(stream);

        assertThat(service.execute("fotos/a.jpg")).isSameAs(stream);
    }
}
