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
import com.safralogic.backend.modules.producer.domain.port.ProducerListPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para {@link DeactivateProducersByUserIdService}.
 */
@ExtendWith(MockitoExtension.class)
class DeactivateProducersByUserIdServiceTest {

    @Mock
    private ProducerListPort listPort;

    @Mock
    private ProducerSavePort savePort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateProducersByUserIdService service;

    @Test
    void should_DeactivateAllProducersInBatchAndPublishEvents_when_UserHasActiveProducers() {
        String userId = "user-uuid-001";
        Producer p1 = ProducerFixture.validProducerWithId();
        Producer p2 = ProducerFixture.validProducerWithId();
        when(listPort.findByUserId(userId)).thenReturn(List.of(p1, p2));
        when(savePort.saveAll(anyList())).thenReturn(List.of(p1, p2));

        service.execute(userId);

        verify(savePort).saveAll(anyList());
        verify(eventPublisher, times(2)).publishEvent(org.mockito.ArgumentMatchers.any(ProducerDeletedEvent.class));
    }

    @Test
    void should_SkipSaveAndEvents_when_UserHasNoProducers() {
        String userId = "user-sem-produtores";
        when(listPort.findByUserId(userId)).thenReturn(Collections.emptyList());

        service.execute(userId);

        verify(savePort, never()).saveAll(anyList());
        verify(eventPublisher, never()).publishEvent(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void should_MarkAllProducersAsInactive_when_DeactivatingByUserId() {
        String userId = "user-uuid-002";
        Producer producer = ProducerFixture.validProducerWithId();
        when(listPort.findByUserId(userId)).thenReturn(List.of(producer));
        when(savePort.saveAll(anyList())).thenReturn(List.of(producer));

        service.execute(userId);

        Assertions.assertThat(producer.isActive()).isFalse();
    }
}
