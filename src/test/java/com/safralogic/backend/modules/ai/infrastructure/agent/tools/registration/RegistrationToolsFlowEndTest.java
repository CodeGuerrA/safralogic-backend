package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.field.application.facade.FieldQueryFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerQueryFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmQueryFacade;
import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import org.springframework.data.domain.Page;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.ProducerCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * B1: o fluxo de conversa de cadastro acaba quando a ferramenta de criação propõe com sucesso (o que falta é
 * o clique em Confirmar), e não quando o texto do modelo traz uma frase inteira num pedaço do stream (o texto
 * chega fatiado). Aqui o modelo não existe: só a ferramenta e o estado do fluxo.
 */
class RegistrationToolsFlowEndTest {

    private static final String USER = "kc-dono";
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final ToolCallEventBus bus = new ToolCallEventBus();
    private final FlowStateService flow = new FlowStateService();

    private final FarmModuleFacade createFarm = mock(FarmModuleFacade.class);
    private final FieldModuleFacade createField = mock(FieldModuleFacade.class);
    private final ProducerModuleFacade createProducer = mock(ProducerModuleFacade.class);
    private final ProducerQueryFacade producerQuery = mock(ProducerQueryFacade.class);
    private final FarmQueryFacade farmQuery = mock(FarmQueryFacade.class);
    private final FieldQueryFacade fieldQuery = mock(FieldQueryFacade.class);

    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade producerFacade = mock(
            com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade.class);

    private final FarmTools farmTools = new FarmTools(createFarm, new ProducerNameResolver(producerQuery),
            mock(FarmNameResolver.class), bus, flow, actions.service);
    private final FieldTools fieldTools = new FieldTools(createField, bus, flow,
            new FarmNameResolver(farmQuery, producerFacade::findProducerById),
            mock(com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver.class),
            actions.service);
    private final ProducerTools producerTools = new ProducerTools(createProducer, producerQuery,
            new ProducerNameResolver(producerQuery), bus, flow, actions.service, DocumentMaskingFixtures.documentCheck());

    private static Producer producer(String name) {
        return Producer.builder().id(7L).name(name).build();
    }

    private static Farm farm(String name) {
        return Farm.builder().id(9L).name(name).build();
    }

    private void startFlow(FlowState state) {
        flow.setFlow(USER, state);
    }

    @Test
    void createFarm_success_endsTheFlow() {
        startFlow(FlowState.FARM_ACTIVE);
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of(producer("João")));

        String result = farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        assertThat(result).contains("Proposta registrada");
        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createFarm_producerNotFound_keepsTheFlowToAskAgain() {
        startFlow(FlowState.FARM_ACTIVE);
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of());
        when(producerQuery.listProducers(eq(USER), anyInt())).thenReturn(List.of());

        farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.FARM_ACTIVE);
    }

    @Test
    void createField_success_endsTheFlow() {
        startFlow(FlowState.FIELD_ACTIVE);
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of(farm("Esperança")));

        String result = fieldTools.createField(
                new FieldCreationRequest("Esperança", "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO"), context);

        assertThat(result).contains("Proposta registrada");
        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createField_farmNotFound_keepsTheFlow() {
        startFlow(FlowState.FIELD_ACTIVE);
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of());
        when(farmQuery.listFarms(eq(USER), anyInt())).thenReturn(List.of());

        fieldTools.createField(
                new FieldCreationRequest("Esperança", "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.FIELD_ACTIVE);
    }

    @Test
    void createProducer_success_endsTheFlow() {
        startFlow(FlowState.REGISTRATION_ACTIVE);

        producerTools.createProducer(
                new ProducerCreationRequest("João", "j@x.com", "6599999999"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createProducer_proposalWritesNothing_theClickDoes() {
        startFlow(FlowState.REGISTRATION_ACTIVE);

        producerTools.createProducer(
                new ProducerCreationRequest("João", "j@x.com", "6599999999"), context);

        org.mockito.Mockito.verifyNoInteractions(createProducer);
        actions.service.confirm(actions.store.last().id(), USER,
                new com.safralogic.backend.modules.ai.domain.model.ActionInput("529.982.247-25"));
        org.mockito.Mockito.verify(createProducer).createProducer(any());
    }
}
