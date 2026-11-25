package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.field.application.facade.FieldQueryFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerQueryFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmQueryFacade;
import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import org.springframework.data.domain.PageImpl;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldRegistrar;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * O que as ferramentas de cadastro fazem com o nome que a pessoa digitou: um só resultado vira proposta (e só
 * grava no Confirmar); nenhum ou vários mostra as opções como botões e não propõe nada. O dono dos dados vem
 * sempre do contexto do servidor (SEC-04).
 */
class RegistrationToolsLookupTest {

    private static final String USER = "kc-dono";

    private final ToolCallEventBus bus = new ToolCallEventBus();
    private final FlowStateService flow = new FlowStateService();
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

    private final FarmModuleFacade farms = mock(FarmModuleFacade.class);
    private final FieldRegistrar fields = mock(FieldRegistrar.class);

    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final ProducerModuleFacade producers = mock(ProducerModuleFacade.class);
    private final ProducerQueryFacade producerQuery = mock(ProducerQueryFacade.class);
    private final FarmQueryFacade farmQuery = mock(FarmQueryFacade.class);
    private final FieldQueryFacade fieldQuery = mock(FieldQueryFacade.class);
    private final List<String> events = new java.util.ArrayList<>();
    private final ToolCallEventBus recordingBus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };

    private final FarmTools farmTools = new FarmTools(farms, farmQuery, new ProducerNameResolver(producerQuery),
            mock(FarmNameResolver.class), recordingBus, flow, actions.service);
    private final FieldTools fieldTools = new FieldTools(fields, fieldQuery, recordingBus, flow, new FarmNameResolver(farmQuery, producers::findProducerById),
            mock(com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver.class),
            actions.service);
    private final ProducerTools producerTools = new ProducerTools(producers, producerQuery, new ProducerNameResolver(producerQuery), bus, flow, actions.service);

    private List<String> choiceEvents() {
        return events.stream().filter(event -> event.startsWith("{\"event\":\"choices\"")).toList();
    }

    private static Producer producer(Long id, String name) {
        return Producer.builder().id(id).name(name).build();
    }

    private static Farm farm(Long id, String name) {
        return Farm.builder().id(id).name(name).build();
    }

    private static FarmCreationRequest farmRequest() {
        return new FarmCreationRequest("Esperança", "Sorriso", "MT", "João");
    }

    private static FieldCreationRequest fieldRequest() {
        return new FieldCreationRequest("Esperança", "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO");
    }

    @Test
    void createFarm_withTwoProducersWithTheName_offersThemAsButtons_andProposesNothing() {
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of(producer(1L, "João Silva"), producer(2L, "João Souza")));

        String message = farmTools.createFarm(farmRequest(), context);

        assertThat(message).contains("botões").contains("Nada foi gravado");
        assertThat(choiceEvents()).containsExactly(
                "{\"event\":\"choices\",\"items\":["
                        + "{\"label\":\"João Silva\",\"value\":\"Criar a fazenda Esperança em Sorriso (MT) para o produtor \\\"João Silva\\\"\"},"
                        + "{\"label\":\"João Souza\",\"value\":\"Criar a fazenda Esperança em Sorriso (MT) para o produtor \\\"João Souza\\\"\"}]}");
        assertThat(actions.store.all()).isEmpty();
        verify(farms, never()).createFarm(any());
    }

    @Test
    void createFarm_withNoProducerWithTheName_offersTheUsersOwnProducers() {
        when(producerQuery.findProducersByName(USER, "Joao")).thenReturn(List.of());
        when(producerQuery.listProducers(eq(USER), anyInt())).thenReturn(List.of(producer(1L, "Ana Lima")));

        farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "Joao"), context);

        assertThat(choiceEvents()).containsExactly(
                "{\"event\":\"choices\",\"items\":[{\"label\":\"Ana Lima\","
                        + "\"value\":\"Criar a fazenda Esperança em Sorriso (MT) para o produtor \\\"Ana Lima\\\"\"}]}");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void createFarm_proposesWithTheProducerFromTheSystem_andOnlyTheConfirmCreatesItForTheContextUser() {
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of(producer(7L, "João Silva")));

        String message = farmTools.createFarm(farmRequest(), context);

        // Antes do clique: nada na fachada de escrita; o resumo traz o nome do produtor lido do sistema.
        verify(farms, never()).createFarm(any());
        assertThat(message).contains("Esperança");
        assertThat(actions.store.last().summaryLines()).containsExactly("Fazenda: Esperança", "Cidade: Sorriso",
                "Estado: MT", "Produtor: João Silva");

        actions.service.confirm(actions.store.last().id(), USER);

        ArgumentCaptor<CreateFarmDomainRequest> captor = ArgumentCaptor.forClass(CreateFarmDomainRequest.class);
        verify(farms).createFarm(captor.capture());
        assertThat(captor.getValue().producerId()).isEqualTo(7L);
        assertThat(captor.getValue().userId()).isEqualTo(USER);
    }

    @Test
    void createField_withTwoFarmsWithTheName_offersThemAsButtons_andProposesNothing() {
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of(farm(1L, "Esperança I"), farm(2L, "Esperança II")));

        String message = fieldTools.createField(fieldRequest(), context);

        assertThat(message).contains("botões").contains("Nada foi gravado");
        assertThat(actions.store.all()).isEmpty();
        verify(fields, never()).createField(any());
    }

    @Test
    void createField_proposes_andOnlyTheConfirmCreatesItInTheFarmFoundForTheContextUser() {
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of(farm(5L, "Esperança")));

        fieldTools.createField(fieldRequest(), context);

        verify(fields, never()).createField(any());
        actions.service.confirm(actions.store.last().id(), USER);

        ArgumentCaptor<CreateFieldDomainRequest> captor = ArgumentCaptor.forClass(CreateFieldDomainRequest.class);
        verify(fields).createField(captor.capture());
        assertThat(captor.getValue().farmId()).isEqualTo(5L);
        assertThat(captor.getValue().userId()).isEqualTo(USER);
    }

    @Test
    void listFields_usesTheUserFromTheContext() {
        List<FieldResponseDetails> expected = List.of();
        when(fieldQuery.listFieldDetailsByFarmName("Esperança", USER)).thenReturn(expected);

        assertThat(fieldTools.listFields("Esperança", context)).isSameAs(expected);
    }

    @Test
    void listProducers_usesTheUserFromTheContext() {
        List<ProducerResponseDetails> expected = List.of();
        when(producerQuery.listProducerDetails(USER)).thenReturn(expected);

        assertThat(producerTools.listProducers(context)).isSameAs(expected);
    }

    @Test
    void withoutAUserInTheContext_noToolReachesAService() {
        assertThatThrownBy(() -> farmTools.createFarm(farmRequest(), withoutUser))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> fieldTools.createField(fieldRequest(), withoutUser))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> fieldTools.listFields("x", withoutUser)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> producerTools.listProducers(withoutUser)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(farms, fields, producers);
        assertThat(actions.store.all()).isEmpty();
    }
    @Test
    void createField_withTwoFarmsWithTheName_buttonValueCarriesTheDataAlreadyGiven() {
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of(farm(1L, "Esperança I"), farm(2L, "Esperança II")));

        fieldTools.createField(fieldRequest(), context);

        assertThat(lastChoices()).isEqualTo("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Esperança I\",\"value\":\"Criar o talhão Talhão 01 na fazenda \\\"Esperança I\\\", com 10 ha, cultura SOJA, solo ARGILOSO\"},"
                + "{\"label\":\"Esperança II\",\"value\":\"Criar o talhão Talhão 01 na fazenda \\\"Esperança II\\\", com 10 ha, cultura SOJA, solo ARGILOSO\"}]}");
    }

    @Test
    void createField_calledWithoutTheFarm_offersTheFarmsAsButtons_andSavesNothing() {
        when(farmQuery.listFarms(eq(USER), anyInt())).thenReturn(List.of(farm(1L, "Esperança I"), farm(2L, "Esperança II")));

        String message = fieldTools.createField(
                new FieldCreationRequest(null, "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO"), context);

        assertThat(message).contains("botões").doesNotContain("''");
        assertThat(choiceEvents()).hasSize(1);
        assertThat(lastChoices()).contains("\"label\":\"Esperança II\"");
        assertThat(actions.store.all()).isEmpty();
        verify(fields, never()).createField(any());
    }

    @Test
    void createFarm_calledWithoutTheProducer_offersTheProducersAsButtons_andSavesNothing() {
        when(producerQuery.listProducers(eq(USER), anyInt()))
                .thenReturn(List.of(producer(1L, "Ana Lima"), producer(2L, "Bruno Reis")));

        String message = farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", null), context);

        assertThat(message).contains("botões").doesNotContain("''");
        assertThat(lastChoices()).contains("\"label\":\"Bruno Reis\"")
                .contains("\"value\":\"Criar a fazenda Esperança em Sorriso (MT) para o produtor \\\"Bruno Reis\\\"\"");
        assertThat(actions.store.all()).isEmpty();
        verify(farms, never()).createFarm(any());
    }

    @Test
    void updateField_severalFields_buttonValueIsTheEditRequestWithOnlyWhatChanges() {
        var fieldResolver = mock(com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver.class);
        when(fieldResolver.resolve(USER, null)).thenReturn(
                new com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver.Resolution(
                        null, "Qual talhão você quer usar?", List.of("Talhão 1, fazenda Boa Vista", "Talhão 2")));
        FieldTools tools = new FieldTools(fields, fieldQuery, recordingBus, flow,
                new FarmNameResolver(farmQuery, producers::findProducerById), fieldResolver, actions.service);

        tools.updateField(new com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FieldUpdateRequest(null,
                "Pivô Norte", new BigDecimal("12.5"), null, null), context);

        assertThat(lastChoices()).isEqualTo("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Talhão 1, fazenda Boa Vista\",\"value\":\"Editar o \\\"Talhão 1, fazenda Boa Vista\\\": nome novo Pivô Norte, área 12,5 ha\"},"
                + "{\"label\":\"Talhão 2\",\"value\":\"Editar o \\\"Talhão 2\\\": nome novo Pivô Norte, área 12,5 ha\"}]}");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void createField_blankFarmNameAndASingleFarm_usesItWithoutButtons() {
        when(farmQuery.listFarms(eq(USER), anyInt())).thenReturn(List.of(farm(5L, "Esperança")));

        fieldTools.createField(new FieldCreationRequest(" ", "Talhão 01", new BigDecimal("10"), "SOJA", "ARGILOSO"),
                context);

        assertThat(choiceEvents()).isEmpty();
        assertThat(actions.store.last().summaryLines()).contains("Fazenda: Esperança");
    }

    @Test
    void createFarm_blankProducerNameAndASingleProducer_usesItWithoutButtons() {
        when(producerQuery.listProducers(eq(USER), anyInt())).thenReturn(List.of(producer(7L, "Ana Lima")));

        farmTools.createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", null), context);

        assertThat(choiceEvents()).isEmpty();
        assertThat(actions.store.last().summaryLines()).contains("Produtor: Ana Lima");
    }

    private String lastChoices() {
        return choiceEvents().get(choiceEvents().size() - 1);
    }
}
