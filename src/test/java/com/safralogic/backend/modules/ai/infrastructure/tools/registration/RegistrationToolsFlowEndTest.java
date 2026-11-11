package com.safralogic.backend.modules.ai.infrastructure.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.ProducerCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.farm.application.service.SearchFarmByNameService;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.application.service.FindAllProducerDetailsService;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

/**
 * B1: o fluxo de conversa de cadastro acaba quando a ferramenta de criação termina com sucesso, e não
 * quando o texto do modelo traz a frase "criada com sucesso" inteira num pedaço do stream (o texto chega
 * fatiado). Aqui o modelo não existe: só a ferramenta e o estado do fluxo.
 */
class RegistrationToolsFlowEndTest {

    private static final String USER = "kc-dono";
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final ToolCallEventBus bus = mock(ToolCallEventBus.class);
    private final FlowStateService flow = new FlowStateService();

    private final CreateFarmService createFarm = mock(CreateFarmService.class);
    private final SearchProducerService searchProducer = mock(SearchProducerService.class);
    private final CreateFieldService createField = mock(CreateFieldService.class);
    private final SearchFarmByNameService searchFarm = mock(SearchFarmByNameService.class);
    private final CreateProducerService createProducer = mock(CreateProducerService.class);

    private final FarmTools farmTools = new FarmTools(createFarm, searchProducer, bus,
            flow, mock(FindFarmsByUserIdService.class));
    private final FieldTools fieldTools = new FieldTools(createField, bus, flow,
            mock(FindFieldByFarmNameService.class), searchFarm);
    private final ProducerTools producerTools = new ProducerTools(createProducer,
            mock(FindAllProducerDetailsService.class), bus, flow);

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
        when(searchProducer.execute(USER, "João")).thenReturn(List.of(producer("João")));

        String result = farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        assertThat(result).contains("criada com sucesso");
        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createFarm_producerNotFound_keepsTheFlowToAskAgain() {
        startFlow(FlowState.FARM_ACTIVE);
        when(searchProducer.execute(USER, "João")).thenReturn(List.of());

        farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.FARM_ACTIVE);
    }

    @Test
    void createFarm_serviceFails_keepsTheFlow() {
        startFlow(FlowState.FARM_ACTIVE);
        when(searchProducer.execute(USER, "João")).thenReturn(List.of(producer("João")));
        doThrow(new IllegalStateException("falha")).when(createFarm).execute(any());

        assertThatThrownBy(
                () -> farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context))
                .isInstanceOf(IllegalStateException.class);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.FARM_ACTIVE);
    }

    @Test
    void createField_success_endsTheFlow() {
        startFlow(FlowState.FIELD_ACTIVE);
        when(searchFarm.execute("Esperança", USER)).thenReturn(List.of(farm("Esperança")));

        String result = fieldTools.createField(
                new FieldCreationRequest("Esperança", "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO"), context);

        assertThat(result).contains("criado com sucesso");
        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createField_farmNotFound_keepsTheFlow() {
        startFlow(FlowState.FIELD_ACTIVE);
        when(searchFarm.execute("Esperança", USER)).thenReturn(List.of());

        fieldTools.createField(
                new FieldCreationRequest("Esperança", "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.FIELD_ACTIVE);
    }

    @Test
    void createProducer_success_endsTheFlow() {
        startFlow(FlowState.REGISTRATION_ACTIVE);

        producerTools.createProducer(
                new ProducerCreationRequest("João", "j@x.com", "6599999999", "52998224725", DocumentType.CPF), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createProducer_serviceFails_keepsTheFlow() {
        startFlow(FlowState.REGISTRATION_ACTIVE);
        doThrow(new IllegalStateException("falha")).when(createProducer).execute(any());

        assertThatThrownBy(() -> producerTools.createProducer(
                new ProducerCreationRequest("João", "j@x.com", "6599999999", "52998224725", DocumentType.CPF), context))
                .isInstanceOf(IllegalStateException.class);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.REGISTRATION_ACTIVE);
    }
}
