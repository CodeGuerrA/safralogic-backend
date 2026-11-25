package com.safralogic.backend.modules.storage.infrastructure.s3.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.storage.domain.exception.StorageException;
import com.safralogic.backend.modules.storage.infrastructure.s3.exception.StorageObjectNotFoundException;
import com.safralogic.backend.modules.storage.infrastructure.s3.config.S3StorageProperties;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import io.minio.messages.ErrorResponse;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Objeto que não existe no bucket é "não encontrado" (404 para quem pediu), não falha do servidor. Qualquer
 * outro erro do storage continua sendo StorageException (500).
 */
class S3StorageAdapterTest {

    private final MinioClient client = mock(MinioClient.class);
    private final S3StorageAdapter adapter = new S3StorageAdapter(client,
            new S3StorageProperties("http://storage.test", "key", "secret", "safralogic"));

    /**
     * Com a resposta HTTP, como o MinIO monta o erro de verdade: o logback 1.5.34 chama o toString() da exceção ao
     * registrá-la, e o do MinIO lê a requisição da resposta.
     */
    private static ErrorResponseException storageError(String code) {
        Response response = new Response.Builder()
                .request(new Request.Builder().url("http://storage.test/safralogic/obj").build())
                .protocol(Protocol.HTTP_1_1)
                .code(code.equals("NoSuchKey") ? 404 : 500)
                .message(code)
                .build();
        return new ErrorResponseException(new ErrorResponse(code, "msg", "safralogic", "obj", "/obj", "req", "host"),
                response, null);
    }

    @Test
    void getObject_ofAMissingObject_isANotFoundBusinessError_with404() throws Exception {
        when(client.getObject(any(GetObjectArgs.class))).thenThrow(storageError("NoSuchKey"));

        assertThatThrownBy(() -> adapter.getObject("relatorios/9.pdf"))
                .isInstanceOfSatisfying(StorageObjectNotFoundException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getErrorCode()).isEqualTo("storage.object-not-found");
                });
    }

    @Test
    void getObject_withAnyOtherStorageFailure_staysAStorageException() throws Exception {
        when(client.getObject(any(GetObjectArgs.class))).thenThrow(storageError("InternalError"));

        assertThatThrownBy(() -> adapter.getObject("relatorios/9.pdf")).isInstanceOf(StorageException.class);
    }

    @Test
    void sizeOf_returnsTheObjectSizeFromTheMetadata_withoutReadingTheContent() throws Exception {
        StatObjectResponse stat = mock(StatObjectResponse.class);
        when(stat.size()).thenReturn(245_760L);
        when(client.statObject(any(StatObjectArgs.class))).thenReturn(stat);

        assertThat(adapter.sizeOf("relatorios/9.pdf")).isEqualTo(245_760L);
        verify(client, never()).getObject(any(GetObjectArgs.class));
    }

    @Test
    void sizeOf_ofAMissingObject_isANotFoundBusinessError_with404() throws Exception {
        when(client.statObject(any(StatObjectArgs.class))).thenThrow(storageError("NoSuchKey"));

        assertThatThrownBy(() -> adapter.sizeOf("relatorios/9.pdf"))
                .isInstanceOfSatisfying(StorageObjectNotFoundException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getErrorCode()).isEqualTo("storage.object-not-found");
                });
    }

    @Test
    void sizeOf_withAnyOtherStorageFailure_staysAStorageException() throws Exception {
        when(client.statObject(any(StatObjectArgs.class))).thenThrow(storageError("InternalError"));

        assertThatThrownBy(() -> adapter.sizeOf("relatorios/9.pdf")).isInstanceOf(StorageException.class);
    }
}
