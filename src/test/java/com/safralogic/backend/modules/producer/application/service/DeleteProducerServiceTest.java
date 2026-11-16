package com.safralogic.backend.modules.producer.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;
import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;

/** Excluir produtor: só o dono exclui, grava desativado e dispara a cascata nas fazendas. */
@ExtendWith(MockitoExtension.class)
class DeleteProducerServiceTest {

    @Mock private ProducerFindPort findPort;
    @Mock private ProducerSavePort savePort;
    @Mock private CycleFindPort cycleFindPort;
    @Mock private ApplicationEventPublisher eventPublisher;
    @InjectMocks private DeleteProducerService service;

    @Test
    void owner_deactivatesTheProducer_andPublishesTheCascadeEvent() {
        Producer producer = Producer.builder().id(5L).userId("ana").active(true).build();
        when(findPort.findById(5L, "ana")).thenReturn(Optional.of(producer));

        service.execute(5L, "ana");

        ArgumentCaptor<Producer> saved = ArgumentCaptor.forClass(Producer.class);
        verify(savePort).save(saved.capture());
        assertThat(saved.getValue().isActive()).isFalse();
        assertThat(saved.getValue().getDeactivatedAt()).isNotNull();
        verify(eventPublisher).publishEvent(new ProducerDeletedEvent(5L, "ana"));
    }

    @Test
    void producerOfAnotherAccountOrMissing_isNotFound_andNothingIsSavedNorPublished() {
        when(findPort.findById(5L, "bruno")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(5L, "bruno")).isInstanceOf(ProducerNotFoundException.class);

        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_fieldWithActiveCycle_lancaConflito() {
        Producer producer = Producer.builder().id(5L).userId("ana").active(true).build();
        when(findPort.findById(5L, "ana")).thenReturn(Optional.of(producer));
        when(cycleFindPort.existsActiveByProducerId(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.execute(5L, "ana"))
                .isInstanceOfSatisfying(ProducerBusinessException.class, thrown -> {
                    assertThat(thrown.getProducerErrorCode()).isEqualTo(ProducerErrorCode.PRODUCER_HAS_ACTIVE_CYCLE);
                    assertThat(thrown.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                });

        assertThat(producer.isActive()).isTrue();
        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_producerOfAnotherAccountWithActiveCycle_lancaNaoEncontrado() {
        when(findPort.findById(5L, "bruno")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(5L, "bruno")).isInstanceOf(ProducerNotFoundException.class);

        verify(cycleFindPort, never()).existsActiveByProducerId(any());
    }
}
