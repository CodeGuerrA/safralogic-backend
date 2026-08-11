package com.safralogic.backend.modules.producer.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.shared.util.DocumentHashingUtil;

/**
 * Testes unitários para o serviço {@link CreateProducerService}.
 */
@ExtendWith(MockitoExtension.class)
class CreateProducerServiceTest {

    @Mock
    private ProducerSavePort savePort;

    @Mock
    private ProducerEmailValidator emailValidator;

    @Mock
    private ProducerDocumentValidator documentValidator;

    @Mock
    private DocumentHashingUtil documentHashingUtil;

    @InjectMocks
    private CreateProducerService createProducerService;

    @Test
    @DisplayName("Deve criar um produtor com sucesso quando os dados forem validos")
    void should_create_producer_when_valid_data() {
        // Arrange
        CreateProducerDomainRequest request = ProducerFixture.validCreateDomainRequest();
        Producer expectedProducer = ProducerFixture.validProducerWithId();

        when(emailValidator.validate(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(documentHashingUtil.hash(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(documentValidator.validate(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(savePort.save(any(Producer.class))).thenReturn(expectedProducer);

        // Act
        Producer result = createProducerService.execute(request);

        // Assert
        assertNotNull(result);
        assertEquals(expectedProducer.getName(), result.getName());
        assertEquals(expectedProducer.getEmail(), result.getEmail());
        assertEquals(expectedProducer.getDocument(), result.getDocument());
        assertTrue(result.isActive());

        verify(emailValidator, times(1)).validate(anyString());
        verify(documentValidator, times(1)).validate(anyString());
        verify(savePort, times(1)).save(any(Producer.class));
    }
}
