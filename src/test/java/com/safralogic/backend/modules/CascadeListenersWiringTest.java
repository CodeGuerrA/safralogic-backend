package com.safralogic.backend.modules;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.application.listener.ProducerDeletedEventListener;
import com.safralogic.backend.modules.farm.application.service.DeactivateFarmsByProducerIdService;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.listener.FarmDeletedEventListener;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;
import com.safralogic.backend.modules.cycle.application.listener.CloseCyclesOnFieldDeletedListener;
import com.safralogic.backend.modules.cycle.application.service.CloseActiveCycleByFieldIdService;
import com.safralogic.backend.modules.operation.application.listener.FieldDeletedEventListener;
import com.safralogic.backend.modules.operation.application.service.DeactivateOperationsByFieldIdService;
import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;

/**
 * A exclusão em cascata (produtor, fazenda, talhão) só acontece se cada listener estiver registrado no
 * publicador de eventos e levar os ids do evento ao serviço certo. Publica os eventos de verdade num contexto
 * Spring mínimo (os quatro listeners reais, os serviços de cascata trocados por dublês) e confere quem foi
 * acionado e com quais ids. Se alguém tirar o {@code @EventListener} de um deles, a cascata para em silêncio
 * e este teste falha.
 */
class CascadeListenersWiringTest {

    private final DeactivateFarmsByProducerIdService farms = mock(DeactivateFarmsByProducerIdService.class);
    private final DeactivateFieldsByFarmIdService fields = mock(DeactivateFieldsByFarmIdService.class);
    private final DeactivateOperationsByFieldIdService operations = mock(DeactivateOperationsByFieldIdService.class);
    private final CloseActiveCycleByFieldIdService cycles = mock(CloseActiveCycleByFieldIdService.class);

    private AnnotationConfigApplicationContext context;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.registerBean(DeactivateFarmsByProducerIdService.class, () -> farms);
        context.registerBean(DeactivateFieldsByFarmIdService.class, () -> fields);
        context.registerBean(DeactivateOperationsByFieldIdService.class, () -> operations);
        context.registerBean(CloseActiveCycleByFieldIdService.class, () -> cycles);
        context.register(ProducerDeletedEventListener.class, FarmDeletedEventListener.class,
                FieldDeletedEventListener.class, CloseCyclesOnFieldDeletedListener.class);
        context.refresh();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void producerDeleted_deactivatesTheFarmsOfThatProducerAndNothingElse() {
        context.publishEvent(new ProducerDeletedEvent(42L, "ana"));

        verify(farms).execute(42L, "ana");
        verifyNoMoreInteractions(farms, fields, operations, cycles);
    }

    @Test
    void farmDeleted_deactivatesTheFieldsOfThatFarmAndNothingElse() {
        context.publishEvent(new FarmDeletedEvent(10L, "ana"));

        verify(fields).execute(10L, "ana");
        verifyNoMoreInteractions(farms, fields, operations, cycles);
    }

    @Test
    void fieldDeleted_deactivatesItsOperationsAndClosesItsActiveCycle() {
        context.publishEvent(new FieldDeletedEvent(7L, "ana"));

        verify(operations).execute(7L, "ana");
        verify(cycles).execute(7L);
        verifyNoMoreInteractions(farms, fields, operations, cycles);
    }
}
