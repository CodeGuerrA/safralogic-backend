package com.safralogic.backend.shared.exception.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.util.TypeInformation;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;

class InvalidSortHandlingTest {

    private final ValidationExceptionHandler validation = mock(ValidationExceptionHandler.class);
    private final GenericExceptionHandler generic = mock(GenericExceptionHandler.class);
    private final AdvancedGlobalExceptionHandler handler = new AdvancedGlobalExceptionHandler(
            validation, mock(BusinessExceptionHandler.class), mock(SecurityExceptionHandler.class),
            mock(PersistenceExceptionHandler.class), generic);
    private final WebRequest request = mock(WebRequest.class);

    private PropertyReferenceException invalidSort() {
        return new PropertyReferenceException("nope", TypeInformation.of(String.class), List.of());
    }

    @Test
    void should_AnswerBadRequest_When_RepositoryWrapsInvalidSort() {
        when(validation.handleInvalidSort(any(), any())).thenReturn(ResponseEntity.badRequest().build());

        var response = handler.handleDataAccessUsage(
                new InvalidDataAccessApiUsageException("sort", invalidSort()), request);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        verify(generic, never()).handle(any(), any());
    }

    @Test
    void should_KeepGenericHandling_When_UsageErrorIsSomethingElse() {
        var other = new InvalidDataAccessApiUsageException("outro erro");

        handler.handleDataAccessUsage(other, request);

        verify(generic).handle(other, request);
        verify(validation, never()).handleInvalidSort(any(), any());
    }
}
