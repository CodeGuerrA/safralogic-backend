package com.safralogic.backend.modules.farm.application.listener;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.service.DeactivateFarmsByProducerIdService;
import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;

/**
 * Testes unitários para {@link ProducerDeletedEventListener}.
 *
 * <p>
 * Verifica que, ao receber um {@link ProducerDeletedEvent}, o listener
 * delega corretamente para o {@link DeactivateFarmsByProducerIdService},
 * que efetua a cascata de soft delete nas fazendas.
 */
@ExtendWith(MockitoExtension.class)
class ProducerDeletedEventListenerTest {

    @Mock
    private DeactivateFarmsByProducerIdService deactivateFarmsByProducerIdService;

    @InjectMocks
    private ProducerDeletedEventListener listener;

    /**
     * Cenário: evento de produtor deletado recebido.
     * Deve delegar para o DeactivateFarmsByProducerIdService com os dados corretos.
     */
    @Test
    void should_DelegateToDeactivateFarmsService_when_ProducerDeletedEventReceived() {
        // Arrange
        Long producerId = 42L;
        String userId = "user-uuid-cascata";
        ProducerDeletedEvent event = new ProducerDeletedEvent(producerId, userId);

        // Act
        listener.onProducerDeleted(event);

        // Assert — o service de cascata deve ser acionado com o producerId e userId
        // corretos
        verify(deactivateFarmsByProducerIdService).execute(producerId, userId);
    }
}
