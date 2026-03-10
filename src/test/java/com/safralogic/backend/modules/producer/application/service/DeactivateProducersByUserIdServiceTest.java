package com.safralogic.backend.modules.producer.application.service;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import java.util.Collections;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para {@link DeactivateProducersByUserIdService}.
 *
 * <p>
 * Cobre os cenários:
 * <ul>
 * <li>Happy path: produtores encontrados são inativados em batch, e eventos
 * publicados</li>
 * <li>Edge case: nenhum produtor encontrado — saveAll e publishEvent não devem
 * ser chamados</li>
 * <li>Comportamento: soft delete aplicado antes da publicação de eventos</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DeactivateProducersByUserIdServiceTest {

    @Mock
    private ProducerFindPort findPort;

    @Mock
    private ProducerSavePort savePort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateProducersByUserIdService service;

    /**
     * Cenário: usuário com produtores ativos.
     * Deve inativar todos em batch e publicar um evento por produtor.
     */
    @Test
    void should_DeactivateAllProducersInBatchAndPublishEvents_when_UserHasActiveProducers() {
        // Arrange
        String userId = "user-uuid-001";
        Producer p1 = ProducerFixture.validProducerWithId();
        Producer p2 = ProducerFixture.validProducerWithId();
        when(findPort.findByUserId(userId)).thenReturn(List.of(p1, p2));
        when(savePort.saveAll(anyList())).thenReturn(List.of(p1, p2));

        // Act
        service.execute(userId);

        // Assert
        verify(savePort).saveAll(anyList());
        // Deve publicar um evento para cada produtor (2 produtores → 2 eventos)
        verify(eventPublisher, times(2)).publishEvent(org.mockito.ArgumentMatchers.any(ProducerDeletedEvent.class));
    }

    /**
     * Cenário: usuário sem produtores.
     * Não deve chamar saveAll nem publicar nenhum evento.
     */
    @Test
    void should_SkipSaveAndEvents_when_UserHasNoProducers() {
        // Arrange
        String userId = "user-sem-produtores";
        when(findPort.findByUserId(userId)).thenReturn(Collections.emptyList());

        // Act
        service.execute(userId);

        // Assert
        verify(savePort, never()).saveAll(anyList());
        verify(eventPublisher, never()).publishEvent(org.mockito.ArgumentMatchers.any());
    }

    /**
     * Cenário: verifica que o soft delete é aplicado em todos os produtores antes
     * do saveAll.
     */
    @Test
    void should_MarkAllProducersAsInactive_when_DeactivatingByUserId() {
        // Arrange
        String userId = "user-uuid-002";
        Producer producer = ProducerFixture.validProducerWithId();
        when(findPort.findByUserId(userId)).thenReturn(List.of(producer));
        when(savePort.saveAll(anyList())).thenReturn(List.of(producer));

        // Act
        service.execute(userId);

        // Assert — produtor deve estar inativo após o deactivate()
        Assertions.assertThat(producer.isActive()).isFalse();
    }
}
