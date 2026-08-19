package com.safralogic.backend.modules.producer.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentUpdateValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailUpdateValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.shared.util.DocumentHashingUtil;

/**
 * Testes unitários para o serviço {@link UpdateProducerService}.
 */
@ExtendWith(MockitoExtension.class)
class UpdateProducerServiceTest {

    @Mock
    private ProducerFindPort findPort;

    @Mock
    private ProducerUpdatePort updatePort;

    @Mock
    private ProducerEmailUpdateValidator emailUpdateValidator;

    @Mock
    private ProducerDocumentUpdateValidator documentUpdateValidator;

    @Mock
    private DocumentHashingUtil documentHashingUtil;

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

        when(findPort.findById(request.id(), request.userId())).thenReturn(Optional.of(existingProducer));
        when(documentHashingUtil.hash(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(updatePort.update(any(Producer.class))).thenReturn(updatedProducer);

        // Act
        Producer result = updateProducerService.execute(request);

        // Assert
        assertNotNull(result);
        assertEquals(request.name(), result.getName());
        assertEquals(request.email(), result.getEmail());
        verify(findPort, times(1)).findById(request.id(), request.userId());
        verify(updatePort, times(1)).update(any(Producer.class));
        verify(emailUpdateValidator).validate(existingProducer, request.email());
        verify(documentUpdateValidator).validate(existingProducer, request.document());
    }

    @Test
    @DisplayName("Deve lancar ProducerNotFoundException quando o produtor nao existir")
    void should_throw_exception_when_producer_not_found() {
        // Arrange
        UpdateProducerDomainRequest request = ProducerFixture.validUpdateDomainRequest();
        when(findPort.findById(request.id(), request.userId())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> updateProducerService.execute(request));
        verify(updatePort, never()).update(any());
    }

    /*
     * O documento saiu da tela de edição: ele é guardado como hash irreversível
     * (HMAC com pepper, por LGPD), então não há como exibi-lo para conferência
     * e reenviá-lo. Sem este tratamento, a atualização chamaria hash(null) e
     * estouraria -- ou pior, hash("") gravaria o hash de string vazia por cima
     * do documento real.
     */
    @Test
    @DisplayName("Sem documento no pedido, mantem o que ja estava gravado")
    void execute_requestWithoutDocument_preservaDocumentoAtual() {
        Producer existente = ProducerFixture.validProducer();
        String documentoOriginal = existente.getDocument();
        UpdateProducerDomainRequest request = new UpdateProducerDomainRequest(
                existente.getId(), "Nome Novo", "novo@email.com", "(34) 90000-0000",
                null, null, "user-1");

        when(findPort.findById(request.id(), request.userId())).thenReturn(Optional.of(existente));
        when(updatePort.update(any(Producer.class))).thenAnswer(i -> i.getArgument(0));

        Producer atualizado = updateProducerService.execute(request);

        assertEquals(documentoOriginal, atualizado.getDocument());
        assertEquals("Nome Novo", atualizado.getName());
        verify(documentHashingUtil, never()).hash(anyString());
    }

    @Test
    @DisplayName("Sem documento no pedido, nao revalida o documento")
    void execute_requestWithoutDocument_naoChamaValidadorDeDocumento() {
        // Revalidar um documento que não mudou seria pedir ao validador que
        // comparasse o hash atual consigo mesmo — trabalho inútil que ainda por
        // cima poderia acusar duplicidade contra o próprio produtor.
        Producer existente = ProducerFixture.validProducer();
        UpdateProducerDomainRequest request = new UpdateProducerDomainRequest(
                existente.getId(), "Nome Novo", "novo@email.com", null,
                null, null, "user-1");

        when(findPort.findById(request.id(), request.userId())).thenReturn(Optional.of(existente));
        when(updatePort.update(any(Producer.class))).thenAnswer(i -> i.getArgument(0));

        updateProducerService.execute(request);

        verify(documentUpdateValidator, never()).validate(any(), anyString());
    }
}
