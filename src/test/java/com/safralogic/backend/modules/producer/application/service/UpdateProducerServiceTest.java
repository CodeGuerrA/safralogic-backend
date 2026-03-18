package com.safralogic.backend.modules.producer.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentUpdateValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailUpdateValidator;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para o serviço {@link UpdateProducerService}.
 */
@ExtendWith(MockitoExtension.class)
class UpdateProducerServiceTest {

    @Mock
    private FindProducerService findProducerService;

    @Mock
    private ProducerUpdatePort updatePort;

    @Mock
    private ProducerEmailUpdateValidator emailUpdateValidator;

    @Mock
    private ProducerDocumentUpdateValidator documentUpdateValidator;

    @InjectMocks
    private UpdateProducerService updateProducerService;

    @Test
    @DisplayName("Deve atualizar um produtor com sucesso quando ele existir")
    void should_update_producer_when_exists() {
        // Arrange
        UpdateProducerDomainRequest request = ProducerFixture.validUpdateDomainRequest();
        Producer existingProducer = ProducerFixture.validProducerWithId();
        Producer updatedProducer = ProducerFixture.validProducerWithId();
        updatedProducer.update(request.name(), request.email(), request.whatsapp(), request.document(),
                request.documentType());

        when(findProducerService.execute(request.id(), request.userId())).thenReturn(existingProducer);
        when(updatePort.update(any(Producer.class))).thenReturn(updatedProducer);

        // Act
        Producer result = updateProducerService.execute(request);

        // Assert
        assertNotNull(result);
        assertEquals(request.name(), result.getName());
        assertEquals(request.email(), result.getEmail());
        verify(findProducerService, times(1)).execute(request.id(), request.userId());
        verify(updatePort, times(1)).update(any(Producer.class));
        verify(emailUpdateValidator).validate(existingProducer, request.email());
        verify(documentUpdateValidator).validate(existingProducer, request.document());
    }

    @Test
    @DisplayName("Deve lancar ProducerNotFoundException quando o produtor nao existir")
    void should_throw_exception_when_producer_not_found() {
        // Arrange
        UpdateProducerDomainRequest request = ProducerFixture.validUpdateDomainRequest();
        when(findProducerService.execute(request.id(), request.userId()))
                .thenThrow(new ProducerNotFoundException(
                        com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", request.id()));

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> updateProducerService.execute(request));
        verify(updatePort, never()).update(any());
    }
}
