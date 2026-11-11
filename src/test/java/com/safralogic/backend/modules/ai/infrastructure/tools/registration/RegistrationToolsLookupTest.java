package com.safralogic.backend.modules.ai.infrastructure.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.farm.application.service.SearchFarmByNameService;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.application.service.FindAllProducerDetailsService;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * O que as ferramentas de cadastro fazem com o nome que a pessoa digitou: um só resultado cria; nenhum ou
 * vários devolve o aviso e não grava nada. O dono dos dados vem sempre do contexto do servidor (SEC-04).
 */
class RegistrationToolsLookupTest {

    private static final String USER = "kc-dono";

    private final ToolCallEventBus bus = mock(ToolCallEventBus.class);
    private final FlowStateService flow = new FlowStateService();
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

    private final FarmModuleFacade farms = mock(FarmModuleFacade.class);
    private final SearchProducerService searchProducer = mock(SearchProducerService.class);
    private final FieldModuleFacade fields = mock(FieldModuleFacade.class);
    private final SearchFarmByNameService searchFarm = mock(SearchFarmByNameService.class);
    private final FindFieldByFarmNameService findFields = mock(FindFieldByFarmNameService.class);
    private final FindAllProducerDetailsService findProducers = mock(FindAllProducerDetailsService.class);

    private final FarmTools farmTools = new FarmTools(farms, searchProducer, bus, flow,
            mock(FindFarmsByUserIdService.class));
    private final FieldTools fieldTools = new FieldTools(fields, bus, flow, findFields, searchFarm);
    private final ProducerTools producerTools = new ProducerTools(mock(ProducerModuleFacade.class), findProducers, bus,
            flow);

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
    void createFarm_withTwoProducersWithTheName_listsThemAndCreatesNothing() {
        when(searchProducer.execute(USER, "João")).thenReturn(List.of(producer(1L, "João Silva"), producer(2L, "João Souza")));

        String message = farmTools.createFarm(farmRequest(), context);

        assertThat(message).startsWith("Erro: Múltiplos produtores").contains("João Silva, João Souza");
        verify(farms, never()).createFarm(any());
    }

    @Test
    void createFarm_creates_withTheProducerFoundAndTheUserFromTheContext() {
        when(searchProducer.execute(USER, "João")).thenReturn(List.of(producer(7L, "João Silva")));

        String message = farmTools.createFarm(farmRequest(), context);

        ArgumentCaptor<CreateFarmDomainRequest> captor = ArgumentCaptor.forClass(CreateFarmDomainRequest.class);
        verify(farms).createFarm(captor.capture());
        assertThat(captor.getValue().producerId()).isEqualTo(7L);
        assertThat(captor.getValue().userId()).isEqualTo(USER);
        assertThat(message).contains("Esperança").contains("João Silva");
    }

    @Test
    void createField_withTwoFarmsWithTheName_listsThemAndCreatesNothing() {
        when(searchFarm.execute("Esperança", USER)).thenReturn(List.of(farm(1L, "Esperança I"), farm(2L, "Esperança II")));

        String message = fieldTools.createField(fieldRequest(), context);

        assertThat(message).startsWith("Erro: Múltiplas fazendas").contains("Esperança I, Esperança II");
        verify(fields, never()).createField(any());
    }

    @Test
    void createField_creates_inTheFarmFoundWithTheUserFromTheContext() {
        when(searchFarm.execute("Esperança", USER)).thenReturn(List.of(farm(5L, "Esperança")));

        fieldTools.createField(fieldRequest(), context);

        ArgumentCaptor<CreateFieldDomainRequest> captor = ArgumentCaptor.forClass(CreateFieldDomainRequest.class);
        verify(fields).createField(captor.capture());
        assertThat(captor.getValue().farmId()).isEqualTo(5L);
        assertThat(captor.getValue().userId()).isEqualTo(USER);
    }

    @Test
    void listFields_usesTheUserFromTheContext() {
        List<FieldResponseDetails> expected = List.of();
        when(findFields.execute("Esperança", USER)).thenReturn(expected);

        assertThat(fieldTools.listFields("Esperança", context)).isSameAs(expected);
    }

    @Test
    void listProducers_usesTheUserFromTheContext() {
        List<ProducerResponseDetails> expected = List.of();
        when(findProducers.execute(USER)).thenReturn(expected);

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

        verifyNoInteractions(farms, fields, searchProducer, searchFarm, findFields, findProducers);
    }
}
