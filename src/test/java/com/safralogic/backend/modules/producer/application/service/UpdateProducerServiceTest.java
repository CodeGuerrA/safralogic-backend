package com.safralogic.backend.modules.producer.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.eq;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para o serviço {@link UpdateProducerService}.
 * Valida a lógica de atualização dos dados de produtores existentes,
 * verificando
 * cenários de sucesso e tratamento de exceções em caso de produtor não
 * localizado.
 */
@ExtendWith(MockitoExtension.class)
class UpdateProducerServiceTest {

    @Mock
    private ProducerFindPort findPort;

    @Mock
    private ProducerUpdatePort updatePort;

    @InjectMocks
    private UpdateProducerService updateProducerService;

    /**
     * Valida a atualização bem-sucedida de um produtor quando o mesmo é encontrado
     * na base.
     * Verifica o fluxo completo de busca, alteração do estado da entidade e
     * persistência.
     */
    @Test
    @DisplayName("Deve atualizar um produtor com sucesso quando ele existir")
    void should_update_producer_when_exists() {
        // Arrange
        UpdateProducerDomainRequest request = ProducerFixture.validUpdateDomainRequest();
        Producer existingProducer = ProducerFixture.validProducerWithId();
        Producer updatedProducer = ProducerFixture.validProducerWithId();
        updatedProducer.update(request.name(), request.email(), request.phone(), request.whatsapp(), request.document(),
                request.documentType());

        when(findPort.findById(request.id())).thenReturn(Optional.of(existingProducer));
        when(updatePort.update(any(Producer.class))).thenReturn(updatedProducer);

        // Act
        Producer result = updateProducerService.execute(request);

        // Assert
        assertNotNull(result);
        assertEquals(request.name(), result.getName());
        assertEquals(request.email(), result.getEmail());
        verify(findPort, times(1)).findById(request.id());
        verify(updatePort, times(1)).update(any(Producer.class));
    }

    /**
     * Garante que o sistema lance uma exceção apropriada quando tenta atualizar
     * um produtor que não consta no banco de dados.
     */
    @Test
    @DisplayName("Deve lancar ProducerNotFoundException quando o produtor nao existir")
    void should_throw_exception_when_producer_not_found() {
        // Arrange
        UpdateProducerDomainRequest request = ProducerFixture.validUpdateDomainRequest();
        when(findPort.findById(request.id())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> updateProducerService.execute(request));
        verify(updatePort, never()).update(any());
    }
}
