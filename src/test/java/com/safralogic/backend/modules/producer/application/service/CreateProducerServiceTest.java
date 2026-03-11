package com.safralogic.backend.modules.producer.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.producer.application.validator.ProducerEmailValidator;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para o serviço {@link CreateProducerService}.
 * Esta classe valida a lógica de negócio para a criação de novos produtores,
 * garantindo que os dados sejam corretamente processados e persistidos através
 * das portas de saída.
 */
@ExtendWith(MockitoExtension.class)
class CreateProducerServiceTest {

    @Mock
    private ProducerSavePort savePort;

    @Mock
    private ProducerEmailValidator emailValidator;

    @InjectMocks
    private CreateProducerService createProducerService;

    /**
     * Valida a execução bem-sucedida da criação de um produtor.
     * Verifica se o serviço processa corretamente a requisição e interage com a
     * porta de persistência
     * para salvar a nova entidade.
     */
    @Test
    @DisplayName("Deve criar um produtor com sucesso quando os dados forem validos")
    void should_create_producer_when_valid_data() {
        // Arrange
        CreateProducerDomainRequest request = ProducerFixture.validCreateDomainRequest();
        Producer expectedProducer = ProducerFixture.validProducerWithId();

        when(emailValidator.validate(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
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
        verify(savePort, times(1)).save(any(Producer.class));
    }
}
