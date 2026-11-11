package com.safralogic.backend.modules.storage.infrastructure.minio.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.infrastructure.minio.exception.StorageObjectNotFoundException;
import com.safralogic.backend.modules.storage.infrastructure.minio.config.MinioProperties;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.errors.ErrorResponseException;
import io.minio.messages.ErrorResponse;

/**
 * Objeto que não existe no bucket é "não encontrado" (404 para quem pediu), não falha do servidor. Qualquer
 * outro erro do storage continua sendo StorageException (500).
 */
class MinioStorageAdapterTest {

    private final MinioClient client = mock(MinioClient.class);
    private final MinioStorageAdapter adapter = new MinioStorageAdapter(client,
            new MinioProperties("http://minio.test", "key", "secret", "safralogic"));

    private static ErrorResponseException minioError(String code) {
        return new ErrorResponseException(new ErrorResponse(code, "msg", "safralogic", "obj", "/obj", "req", "host"),
                null, null);
    }

    @Test
    void missingObject_isANotFoundBusinessError_with404() throws Exception {
        when(client.getObject(any(GetObjectArgs.class))).thenThrow(minioError("NoSuchKey"));

        assertThatThrownBy(() -> adapter.getObject("relatorios/9.pdf"))
                .isInstanceOfSatisfying(StorageObjectNotFoundException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getErrorCode()).isEqualTo("storage.object-not-found");
                });
    }

    @Test
    void anyOtherStorageFailure_staysAStorageException() throws Exception {
        when(client.getObject(any(GetObjectArgs.class))).thenThrow(minioError("InternalError"));

        assertThatThrownBy(() -> adapter.getObject("relatorios/9.pdf")).isInstanceOf(StorageException.class);
    }
}
