package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.PageImpl;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.field.application.facade.FieldQueryFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerQueryFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmQueryFacade;
import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.ai.domain.model.ActionInput;
import com.safralogic.backend.modules.ai.domain.enums.RequiredInput;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmUpdateRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FieldUpdateRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.ProducerCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.ProducerUpdateRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitEditRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.ProducerNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FieldTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.ProducerTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit.VisitTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitScheduleRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.dto.request.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * As ferramentas que gravam só PROPÕEM: antes do clique a fachada de escrita não é chamada; o resumo vem
 * do que está no sistema; o clique grava com o dono do token; e o desfazer devolve o que foi lido na hora de
 * gravar. Sem modelo: as ferramentas são chamadas direto.
 */
class ProposalToolsTest {

    private static final String USER = "kc-dono";
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final FlowStateService flow = new FlowStateService();

    private final ProducerModuleFacade producerFacade = mock(ProducerModuleFacade.class);
    private final FarmModuleFacade farmFacade = mock(FarmModuleFacade.class);
    private final ProducerQueryFacade producerQuery = mock(ProducerQueryFacade.class);
    private final FarmQueryFacade farmQuery = mock(FarmQueryFacade.class);
    private final FieldQueryFacade fieldQuery = mock(FieldQueryFacade.class);
    private final FarmNameResolver farmResolver = new FarmNameResolver(farmQuery, producerFacade::findProducerById);
    private final FieldModuleFacade fieldFacade = mock(FieldModuleFacade.class);
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final VisitModuleFacade visitFacade = mock(VisitModuleFacade.class);

    private final ProducerTools producerTools = new ProducerTools(producerFacade, producerQuery,
            new ProducerNameResolver(producerQuery), bus, flow, actions.service, DocumentMaskingFixtures.documentCheck());
    private final FarmTools farmTools = new FarmTools(farmFacade, new ProducerNameResolver(producerQuery),
            farmResolver, bus, flow, actions.service);
    private final FieldTools fieldTools = new FieldTools(fieldFacade, bus, flow, farmResolver,
            resolver, actions.service);
    private final ActiveCycleLookup activeCycleLookup = mock(ActiveCycleLookup.class);
    private final VisitTools visitTools = new VisitTools(visitFacade, resolver, bus, actions.service,
            activeCycleLookup, flow);

    // ---------- produtor

    /** O produtor guardado no sistema: relido a cada leitura e trocado por cada gravação, como o banco faria. */
    private final AtomicReference<Producer> storedProducer = new AtomicReference<>();

    private static Producer producer(String name, String email, String whatsapp) {
        return Producer.builder().id(7L).name(name).email(email).whatsapp(whatsapp).documentType(DocumentType.CPF)
                .build();
    }

    private void producerIsStored(String name, String email, String whatsapp) {
        storedProducer.set(producer(name, email, whatsapp));
        when(producerQuery.findProducersByName(USER, name))
                .thenAnswer(invocation -> List.of(storedProducer.get()));
        when(producerFacade.findProducerById(7L, USER)).thenAnswer(invocation -> storedProducer.get());
        when(producerFacade.updateProducer(any())).thenAnswer(invocation -> {
            UpdateProducerDomainRequest write = invocation.getArgument(0);
            storedProducer.set(producer(write.name(), write.email(), write.whatsapp()));
            return storedProducer.get();
        });
    }

    @Test
    void createProducer_modelNeverHandlesTheDocument_theCardAsksForIt_andNothingIsWrittenBeforeTheConfirm() {
        String reply = producerTools.createProducer(new ProducerCreationRequest("Ana Lima", "ana@x.com", "65999998888"),
                context);

        assertThat(actions.store.last().summaryLines()).containsExactly("Produtor: Ana Lima", "E-mail: ana@x.com",
                "WhatsApp: 65999998888");
        assertThat(actions.store.last().requiredInput()).isEqualTo(RequiredInput.DOCUMENT);
        assertThat(reply).contains("NADA foi gravado").contains("campo do cartão");
        verify(producerFacade, never()).createProducer(any());
    }

    @Test
    void createProducer_confirmWithTheTypedDocument_writesOnlyTheDigits_withTheTypeInferredFromThem() {
        when(producerFacade.createProducer(any()))
                .thenReturn(Producer.builder().id(9L).name("Ana Lima").documentType(DocumentType.CNPJ).build());
        producerTools.createProducer(new ProducerCreationRequest("Ana Lima", "ana@x.com", "65999998888"), context);

        ActionOutcome outcome = actions.service.confirm(actions.store.last().id(), USER,
                new ActionInput("11.222.333/0001-81"));

        assertThat(outcome.status()).isEqualTo(ActionStatus.SAVED);
        ArgumentCaptor<CreateProducerDomainRequest> written = ArgumentCaptor.forClass(CreateProducerDomainRequest.class);
        verify(producerFacade).createProducer(written.capture());
        assertThat(written.getValue().document()).isEqualTo("11222333000181");
        assertThat(written.getValue().documentType()).isEqualTo(DocumentType.CNPJ);
        assertThat(written.getValue().userId()).isEqualTo(USER);
    }

    @Test
    void updateProducer_summaryShowsBeforeAndAfter_fromTheSystem_andOnlyTheConfirmWrites() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");

        String reply = producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", null, "ana.lima@x.com", null),
                context);

        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().summaryLines()).containsExactly("Produtor: Ana Lima",
                "E-mail: ana@x.com → ana.lima@x.com");
        verify(producerFacade, never()).updateProducer(any());

        actions.service.confirm(actions.store.last().id(), USER);

        ArgumentCaptor<UpdateProducerDomainRequest> captor = ArgumentCaptor.forClass(UpdateProducerDomainRequest.class);
        verify(producerFacade).updateProducer(captor.capture());
        // O que a pessoa não mexeu fica como está; o documento segue intocado (nulo = não mexer).
        assertThat(captor.getValue()).isEqualTo(new UpdateProducerDomainRequest(7L, "Ana Lima", "ana.lima@x.com",
                "65999998888", null, null, USER));
    }

    @Test
    void updateProducer_undoWritesBackTheValuesReadAtTheMomentOfSaving() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");
        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", "Ana Souza", null, null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        assertThat(saved.status()).isEqualTo(ActionStatus.SAVED);
        assertThat(saved.undoActionId()).isNotNull();

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        ArgumentCaptor<UpdateProducerDomainRequest> captor = ArgumentCaptor.forClass(UpdateProducerDomainRequest.class);
        verify(producerFacade, times(2)).updateProducer(captor.capture());
        assertThat(captor.getAllValues().get(1)).isEqualTo(new UpdateProducerDomainRequest(7L, "Ana Lima",
                "ana@x.com", "65999998888", null, null, USER));
    }

    @Test
    void updateProducer_withNothingNew_proposesNothing() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");

        String reply = producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", "Ana Lima", null, null),
                context);

        assertThat(reply).contains("Nada para alterar");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void undo_afterAnotherFieldWasChangedElsewhere_keepsTheForeignEditAndRestoresOnlyTheActionsField() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");
        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", "Ana Souza", null, null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        // Em outra tela, a pessoa trocou o WhatsApp (campo que a ação não mexeu).
        storedProducer.set(producer("Ana Souza", "ana@x.com", "65911112222"));

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        Producer now = storedProducer.get();
        assertThat(now.getName()).isEqualTo("Ana Lima");
        assertThat(now.getWhatsapp()).as("a edição de outra tela fica").isEqualTo("65911112222");
        assertThat(now.getEmail()).isEqualTo("ana@x.com");
    }

    @Test
    void undo_afterTheSameFieldWasChangedElsewhere_failsAndWritesNothing() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");
        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", "Ana Souza", null, null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        storedProducer.set(producer("Ana Maria", "ana@x.com", "65999998888"));

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(undone.message()).isEqualTo("O registro mudou depois da alteração; o desfazer foi cancelado.");
        verify(producerFacade, times(1)).updateProducer(any());
        assertThat(storedProducer.get().getName()).isEqualTo("Ana Maria");
    }

    @Test
    void secondProposalInTheSameRequest_isRefused_andTheFirstCardStaysConfirmable() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");
        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", "Ana Souza", null, null), context);
        UUID first = actions.store.last().id();

        String second = producerTools.createProducer(new ProducerCreationRequest("Bruno", "b@x.com", "65988887777"), context);

        assertThat(second).isEqualTo(
                "Uma alteração por vez: peça para a pessoa confirmar ou cancelar esta antes da próxima.");
        assertThat(actions.store.all()).hasSize(1);
        assertThat(events.stream().filter(e -> e.contains("pending_action"))).hasSize(1);
        assertThat(events).contains(ToolCalls.event("tool_error", AssistantTool.CREATE_PRODUCER));
        assertThat(actions.service.confirm(first, USER).status()).isEqualTo(ActionStatus.SAVED);
    }

    @Test
    void twoProducersWithTheSameName_areToldApartByTheEmail_andTheClickedLabelResolvesWithoutLooping() {
        Producer a = Producer.builder().id(1L).name("Ana Lima").email("ana@a.com").build();
        Producer b = Producer.builder().id(2L).name("Ana Lima").email("ana@b.com").build();
        when(producerQuery.findProducersByName(USER, "Ana Lima")).thenReturn(List.of(a, b));
        when(producerFacade.findProducerById(2L, USER)).thenReturn(b);

        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", "Ana Souza", null, null), context);

        JsonNode choices = lastChoices();
        assertThat(choices.get("items").get(0).get("label").asText()).isEqualTo("Ana Lima, e-mail ana@a.com");
        assertThat(choices.get("items").get(1).get("label").asText()).isEqualTo("Ana Lima, e-mail ana@b.com");
        assertThat(actions.store.all()).isEmpty();

        // O botão leva o pedido inteiro; o modelo devolve à ferramenta o rótulo do botão, e ela escolhe só a segunda.
        assertThat(choices.get("items").get(1).get("value").asText())
                .isEqualTo("Editar o produtor \"Ana Lima, e-mail ana@b.com\": nome novo Ana Souza");
        String clicked = choices.get("items").get(1).get("label").asText();
        producerTools.updateProducer(new ProducerUpdateRequest(clicked, "Ana Souza", null, null), context);

        assertThat(actions.store.all()).hasSize(1);
        assertThat(actions.store.last().summaryLines()).contains("Produtor: Ana Lima", "Nome: Ana Lima → Ana Souza");
        assertThat(actions.store.last().link()).isEqualTo("/produtores/2");
    }

    @Test
    void partialName_lima_findsAnaLima_throughTheFacade() {
        Producer ana = Producer.builder().id(7L).name("Ana Lima").email("ana@x.com").whatsapp("1").build();
        when(producerQuery.findProducersByName(USER, "Lima")).thenReturn(List.of(ana));
        when(producerFacade.findProducerById(7L, USER)).thenReturn(ana);

        producerTools.updateProducer(new ProducerUpdateRequest("Lima", "Ana Souza", null, null), context);

        assertThat(actions.store.last().summaryLines()).contains("Produtor: Ana Lima", "Nome: Ana Lima → Ana Souza");
    }

    @Test
    void fieldUndo_comparesTheAreaByValue_so12050Vs1205IsNotAFalseConflict_andARealChangeIsAConflict() {
        AtomicReference<Field> stored = new AtomicReference<>(Field.builder().id(2L).farmId(4L)
                .identification("Talhão 1").area(new BigDecimal("100.00")).currentCrop("SOJA").soilType("ARGILOSO")
                .build());
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(stored.get(), null));
        when(fieldFacade.findFieldById(2L, USER)).thenAnswer(invocation -> stored.get());
        when(fieldFacade.updateField(any())).thenAnswer(invocation -> {
            UpdateFieldDomainRequest w = invocation.getArgument(0);
            // O banco devolve a área com outra escala: 120.5 vira 120.50.
            stored.set(Field.builder().id(2L).farmId(4L).identification(w.identification())
                    .area(w.area().setScale(2)).currentCrop(w.currentCrop()).soilType(w.soilType()).build());
            return stored.get();
        });
        fieldTools.updateField(new FieldUpdateRequest("Talhão 1", null, new BigDecimal("120.5"), null, null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        assertThat(stored.get().getArea().toPlainString()).isEqualTo("120.50");

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        assertThat(stored.get().getArea()).isEqualByComparingTo("100");

        // Outra tela muda a área de verdade: aí é conflito e nada é gravado.
        fieldTools.updateField(new FieldUpdateRequest("Talhão 1", null, new BigDecimal("120.5"), null, null),
                new ToolContext(ExtractUtils.toolContext("req-2", USER)));
        ActionOutcome saved2 = actions.service.confirm(actions.store.last().id(), USER);
        stored.set(Field.builder().id(2L).farmId(4L).identification("Talhão 1").area(new BigDecimal("130"))
                .currentCrop("SOJA").soilType("ARGILOSO").build());

        ActionOutcome conflict = actions.service.undo(saved2.undoActionId(), USER);

        assertThat(conflict.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(stored.get().getArea()).isEqualByComparingTo("130");
    }

    private JsonNode lastChoices() {
        try {
            return JSON.readTree(events.stream().filter(e -> e.contains("\"choices\"")).reduce((x, y) -> y)
                    .orElseThrow());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- fazenda

    private final AtomicReference<Farm> storedFarm = new AtomicReference<>();

    private static Farm farm(String name, String city, String state) {
        return Farm.builder().id(4L).name(name).city(city).state(state).producerId(1L).build();
    }

    private void farmIsStored(Farm farm) {
        storedFarm.set(farm);
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenAnswer(invocation -> List.of(storedFarm.get()));
        when(farmFacade.findFarmById(4L, USER)).thenAnswer(invocation -> storedFarm.get());
        when(farmFacade.updateFarm(any())).thenAnswer(invocation -> {
            UpdateFarmDomainRequest write = invocation.getArgument(0);
            storedFarm.set(farm(write.name(), write.city(), write.state()));
            return storedFarm.get();
        });
    }

    @Test
    void updateFarm_proposes_thenTheConfirmWrites_andTheUndoRestoresTheOldCity() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));

        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Sinop", null), context);

        verify(farmFacade, never()).updateFarm(any());
        assertThat(actions.store.last().summaryLines()).containsExactly("Fazenda: Esperança",
                "Cidade: Sorriso → Sinop");

        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        actions.service.undo(saved.undoActionId(), USER);

        ArgumentCaptor<UpdateFarmDomainRequest> captor = ArgumentCaptor.forClass(UpdateFarmDomainRequest.class);
        verify(farmFacade, times(2)).updateFarm(captor.capture());
        assertThat(captor.getAllValues().get(0)).isEqualTo(new UpdateFarmDomainRequest(4L, "Esperança", "Sinop", "MT", USER));
        assertThat(captor.getAllValues().get(1)).isEqualTo(new UpdateFarmDomainRequest(4L, "Esperança", "Sorriso", "MT", USER));
    }

    @Test
    void farmUndo_afterAnotherFieldWasChangedElsewhere_keepsTheForeignEdit() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));
        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Sinop", null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        // Outra tela trocou o estado e, junto, o nome: nenhum dos dois é da ação.
        storedFarm.set(farm("Esperança Nova", "Sinop", "GO"));

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        assertThat(storedFarm.get().getCity()).isEqualTo("Sorriso");
        assertThat(storedFarm.get().getName()).isEqualTo("Esperança Nova");
        assertThat(storedFarm.get().getState()).isEqualTo("GO");
    }

    @Test
    void farmUndo_afterTheSameFieldWasChangedElsewhere_failsAndWritesNothing() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));
        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Sinop", null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        storedFarm.set(farm("Esperança", "Lucas do Rio Verde", "MT"));

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(undone.message()).isEqualTo("O registro mudou depois da alteração; o desfazer foi cancelado.");
        verify(farmFacade, times(1)).updateFarm(any());
    }

    @Test
    void renamingOnlyTheCase_isARealChange_notNothingToChange() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));

        farmTools.updateFarm(new FarmUpdateRequest("Esperança", "esperança", null, null), context);

        assertThat(actions.store.last().summaryLines()).contains("Nome: Esperança → esperança");
    }

    @Test
    void farmUndo_afterAnotherScreenChangedOnlyTheCaseOfTheSameName_isAConflict() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));
        farmTools.updateFarm(new FarmUpdateRequest("Esperança", "Esperança Nova", null, null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        storedFarm.set(farm("esperança nova", "Sorriso", "MT"));

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(storedFarm.get().getName()).isEqualTo("esperança nova");
    }

    @Test
    void email_ignoresCase_becauseTheSystemStoresItLowercase() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");

        String same = producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", null, "ANA@X.COM", null),
                context);
        assertThat(same).contains("Nada para alterar");

        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", null, "Ana.Lima@X.com", null),
                new ToolContext(ExtractUtils.toolContext("req-2", USER)));
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        // O fake grava como o sistema: e-mail em minúsculas. Não pode virar falso conflito no desfazer.
        storedProducer.set(producer("Ana Lima", "ana.lima@x.com", "65999998888"));

        assertThat(actions.service.undo(saved.undoActionId(), USER).status()).isEqualTo(ActionStatus.UNDONE);
        assertThat(storedProducer.get().getEmail()).isEqualTo("ana@x.com");
    }

    @Test
    void confirmWithAnOldCard_failsAndWritesNothing() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));
        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Sinop", null), context);
        // Depois do cartão, outra tela mudou a cidade: o "antes" do cartão ("Sorriso") já não vale.
        storedFarm.set(farm("Esperança", "Lucas do Rio Verde", "MT"));

        ActionOutcome outcome = actions.service.confirm(actions.store.last().id(), USER);

        assertThat(outcome.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(outcome.message()).isEqualTo("O registro mudou depois da proposta; peça a alteração de novo.");
        verify(farmFacade, never()).updateFarm(any());
        assertThat(storedFarm.get().getCity()).isEqualTo("Lucas do Rio Verde");
    }

    @Test
    void confirmWhenNothingWouldChange_writesNothing_andDoesNotSayUpdated() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));
        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Sinop", null), context);
        storedFarm.set(farm("Esperança", "Sinop", "MT"));

        ActionOutcome outcome = actions.service.confirm(actions.store.last().id(), USER);

        assertThat(outcome.status()).isEqualTo(ActionStatus.SAVED);
        assertThat(outcome.message()).startsWith("Nada foi alterado").doesNotContain("atualizada");
        assertThat(outcome.undoActionId()).isNull();
        verify(farmFacade, never()).updateFarm(any());
    }

    @Test
    void fieldArea_withMoreThanFourDecimals_isShownAsStored_andTheUndoIsNotAFalseConflict() {
        AtomicReference<Field> stored = new AtomicReference<>(Field.builder().id(2L).farmId(4L)
                .identification("Talhão 1").area(new BigDecimal("100.0000")).currentCrop("SOJA")
                .soilType("ARGILOSO").build());
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(stored.get(), null));
        when(fieldFacade.findFieldById(2L, USER)).thenAnswer(invocation -> stored.get());
        when(fieldFacade.updateField(any())).thenAnswer(invocation -> {
            UpdateFieldDomainRequest w = invocation.getArgument(0);
            // A coluna é numeric(12,4): o banco arredonda o que passar de 4 casas.
            stored.set(Field.builder().id(2L).farmId(4L).identification(w.identification())
                    .area(w.area().setScale(4, java.math.RoundingMode.HALF_UP)).currentCrop(w.currentCrop())
                    .soilType(w.soilType()).build());
            return stored.get();
        });

        // 10 acres = 4,04686 ha.
        fieldTools.updateField(new FieldUpdateRequest("Talhão 1", null, new BigDecimal("4.04686"), null, null),
                context);

        assertThat(actions.store.last().summaryLines()).contains("Área (ha): 100 → 4,0469");
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        assertThat(stored.get().getArea()).isEqualByComparingTo("4.0469");

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        assertThat(stored.get().getArea()).isEqualByComparingTo("100");
    }

    @Test
    void twoFarmsWithTheSameNameAndSameProducerName_areStillToldApart_byTheCity() {
        Farm a = Farm.builder().id(4L).name("Esperança").city("Sorriso").state("MT").producerId(1L).build();
        Farm b = Farm.builder().id(5L).name("Esperança").city("Sinop").state("MT").producerId(2L).build();
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of(a, b));
        when(farmFacade.findFarmById(5L, USER)).thenReturn(b);
        when(producerFacade.findProducerById(1L, USER)).thenReturn(Producer.builder().id(1L).name("Ana Lima").build());
        when(producerFacade.findProducerById(2L, USER)).thenReturn(Producer.builder().id(2L).name("Ana Lima").build());

        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Lucas", null), context);

        JsonNode choices = lastChoices();
        assertThat(choices.get("items").get(0).get("label").asText())
                .isEqualTo("Esperança, produtor Ana Lima, cidade Sorriso");
        assertThat(choices.get("items").get(1).get("label").asText())
                .isEqualTo("Esperança, produtor Ana Lima, cidade Sinop");

        assertThat(choices.get("items").get(1).get("value").asText())
                .isEqualTo("Editar a fazenda \"Esperança, produtor Ana Lima, cidade Sinop\": cidade Lucas");
        farmTools.updateFarm(new FarmUpdateRequest(choices.get("items").get(1).get("label").asText(), null, "Lucas",
                null), context);

        assertThat(actions.store.last().link()).isEqualTo("/fazendas/5");
    }

    @Test
    void twoFarmsWithTheSameName_areToldApartByTheProducer_andTheClickedLabelResolvesWithoutLooping() {
        Farm a = Farm.builder().id(4L).name("Esperança").city("Sorriso").state("MT").producerId(1L).build();
        Farm b = Farm.builder().id(5L).name("Esperança").city("Sinop").state("MT").producerId(2L).build();
        when(farmQuery.searchFarmsByName("Esperança", USER)).thenReturn(List.of(a, b));
        when(farmFacade.findFarmById(5L, USER)).thenReturn(b);
        when(producerFacade.findProducerById(1L, USER)).thenReturn(Producer.builder().id(1L).name("Ana Lima").build());
        when(producerFacade.findProducerById(2L, USER)).thenReturn(Producer.builder().id(2L).name("Bruno Reis").build());

        farmTools.updateFarm(new FarmUpdateRequest("Esperança", null, "Lucas", null), context);

        JsonNode choices = lastChoices();
        assertThat(choices.get("items").get(0).get("label").asText()).isEqualTo("Esperança, produtor Ana Lima");
        assertThat(choices.get("items").get(1).get("label").asText()).isEqualTo("Esperança, produtor Bruno Reis");
        assertThat(actions.store.all()).isEmpty();

        assertThat(choices.get("items").get(1).get("value").asText())
                .isEqualTo("Editar a fazenda \"Esperança, produtor Bruno Reis\": cidade Lucas");
        String clicked = choices.get("items").get(1).get("label").asText();
        farmTools.updateFarm(new FarmUpdateRequest(clicked, null, "Lucas", null), context);

        assertThat(actions.store.all()).hasSize(1);
        assertThat(actions.store.last().link()).isEqualTo("/fazendas/5");
        assertThat(actions.store.last().summaryLines()).contains("Cidade: Sinop → Lucas");
    }

    // ---------- talhão

    @Test
    void updateField_proposes_andNeverCallsTheFacadeBeforeTheConfirm() {
        Field stored = Field.builder().id(2L).farmId(4L).identification("Talhão 1").area(new BigDecimal("10.0"))
                .currentCrop("SOJA").soilType("ARGILOSO").build();
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(stored, null));
        when(fieldFacade.findFieldById(2L, USER)).thenReturn(stored);

        fieldTools.updateField(new FieldUpdateRequest("Talhão 1", null, new BigDecimal("12.5"), null, null), context);

        verify(fieldFacade, never()).updateField(any());
        assertThat(actions.store.last().summaryLines()).containsExactly("Talhão: Talhão 1", "Área (ha): 10 → 12,5");

        actions.service.confirm(actions.store.last().id(), USER);

        ArgumentCaptor<UpdateFieldDomainRequest> captor = ArgumentCaptor.forClass(UpdateFieldDomainRequest.class);
        verify(fieldFacade).updateField(captor.capture());
        assertThat(captor.getValue().area()).isEqualByComparingTo("12.5");
        assertThat(captor.getValue().currentCrop()).isEqualTo("SOJA");
        assertThat(captor.getValue().userId()).isEqualTo(USER);
    }

    @Test
    void createField_withoutTheArea_asksForItInsteadOfFailingOnTheSummary() {
        String reply = fieldTools.createField(new com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto
                .FieldCreationRequest("Esperança", "Talhão 1", null, "SOJA", "ARGILOSO"), context);

        assertThat(reply).isEqualTo("Informe a área do talhão em hectares.");
        assertThat(actions.store.all()).isEmpty();
        assertThat(events).contains(ToolCalls.event("tool_error", AssistantTool.CREATE_FIELD));
    }

    /** Cultura e solo são opcionais: sem eles, o cartão não mostra "Cultura: null". */
    @Test
    void createField_withoutCropAndSoil_summaryLeavesThemOut() {
        farmIsStored(farm("Esperança", "Sorriso", "MT"));

        fieldTools.createField(new com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto
                .FieldCreationRequest("Esperança", "Talhão Norte", new java.math.BigDecimal("12"), null, null), context);

        assertThat(actions.store.last().summaryLines()).containsExactly("Talhão: Talhão Norte",
                "Fazenda: Esperança", "Área: 12 ha");
    }

    // ---------- visita

    private final AtomicReference<Visit> storedVisit = new AtomicReference<>();

    private Visit visit(VisitStatus status) {
        return Visit.builder().id(9L).fieldId(2L).title("Visita de maio").date(java.time.LocalDate.of(2026, 5, 12))
                .diagnosis("Folhas amareladas").activities("Coleta").nextSteps("Voltar em 15 dias").status(status)
                .build();
    }

    private void visitIsStored(Visit visit) {
        storedVisit.set(visit);
        when(visitFacade.findById(9L, USER)).thenAnswer(invocation -> storedVisit.get());
        when(visitFacade.updateVisit(any(), eq(USER))).thenAnswer(invocation -> {
            UpdateVisitDomainRequest write = invocation.getArgument(0);
            storedVisit.set(Visit.builder().id(9L).fieldId(2L).date(storedVisit.get().getDate())
                    .status(VisitStatus.OPEN).title(write.title()).diagnosis(write.diagnosis())
                    .activities(write.activities()).nextSteps(write.nextSteps()).build());
            return storedVisit.get();
        });
    }

    @Test
    void editVisit_proposes_theConfirmWritesOnlyTheTexts_andTheUndoRestoresThem() {
        visitIsStored(visit(VisitStatus.OPEN));

        visitTools.editVisit(new VisitEditRequest(9L, null, "Ferrugem asiática", null, null), context);

        verify(visitFacade, never()).updateVisit(any(), any());
        // A data identifica a visita no cartão: duas visitas podem ter o mesmo título.
        assertThat(actions.store.last().summaryLines()).containsExactly("Visita: Visita de maio", "Data: 12/05/2026",
                "Diagnóstico: Folhas amareladas → Ferrugem asiática");

        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        actions.service.undo(saved.undoActionId(), USER);

        ArgumentCaptor<UpdateVisitDomainRequest> captor = ArgumentCaptor.forClass(UpdateVisitDomainRequest.class);
        verify(visitFacade, times(2)).updateVisit(captor.capture(), eq(USER));
        UpdateVisitDomainRequest write = captor.getAllValues().get(0);
        assertThat(write.diagnosis()).isEqualTo("Ferrugem asiática");
        assertThat(write.title()).isEqualTo("Visita de maio");
        // Itens diagnósticos e fotos ficam fora (nulos): a fachada não mexe neles.
        assertThat(write.diagnosticItems()).isNull();
        assertThat(write.photos()).isNull();
        assertThat(captor.getAllValues().get(1).diagnosis()).isEqualTo("Folhas amareladas");
    }

    @Test
    void visitUndo_afterTheSameTextWasEditedElsewhere_failsAndKeepsTheOtherEdit() {
        visitIsStored(visit(VisitStatus.OPEN));
        visitTools.editVisit(new VisitEditRequest(9L, null, "Ferrugem asiática", null, null), context);
        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);
        storedVisit.set(Visit.builder().id(9L).fieldId(2L).title("Visita de maio").status(VisitStatus.OPEN)
                .diagnosis("Ferrugem e oídio").activities("Coleta").nextSteps("Voltar em 15 dias").build());

        ActionOutcome undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        assertThat(storedVisit.get().getDiagnosis()).isEqualTo("Ferrugem e oídio");
    }

    @Test
    void editVisit_finalizedVisit_proposesNothing() {
        visitIsStored(visit(VisitStatus.FINALIZED));

        String reply = visitTools.editVisit(new VisitEditRequest(9L, "Novo título", null, null, null), context);

        assertThat(reply).contains("finalizada");
        assertThat(actions.store.all()).isEmpty();
    }

    // ---------- agendar visita

    private static final Field TALHAO_3 = Field.builder().id(3L).farmId(4L).identification("Talhão 3").build();

    /** O talhão 3 com a safra de soja em andamento, de 01/09/2026 a 31/03/2027. */
    private void talhao3WithSeasonInProgress() {
        when(resolver.resolve(USER, "talhão 3")).thenReturn(new FieldNameResolver.Resolution(TALHAO_3, null));
        when(activeCycleLookup.findActiveCycle(3L, USER)).thenReturn(Optional.of(Cycle.builder().id(11L)
                .name("Soja 2026/27").startDate(LocalDate.of(2026, 9, 1)).endDate(LocalDate.of(2027, 3, 31))
                .build()));
    }

    @Test
    void scheduleVisit_proposes_andOnlyTheConfirmCreatesTheOpenVisitInTheSeasonInProgress() {
        talhao3WithSeasonInProgress();
        when(resolver.farmNameOf(USER, TALHAO_3)).thenReturn(Optional.of("Esperança"));

        String reply = visitTools.scheduleVisit(
                new VisitScheduleRequest("talhão 3", "Conferir a emergência da soja", "2026-11-20"), context);

        verify(visitFacade, never()).createVisit(any());
        assertThat(reply).doesNotContain("agendada");
        assertThat(actions.store.last().summaryLines()).containsExactly("Visita: Conferir a emergência da soja",
                "Fazenda: Esperança", "Talhão: Talhão 3", "Safra: Soja 2026/27", "Data: 20/11/2026");

        ActionOutcome saved = actions.service.confirm(actions.store.last().id(), USER);

        ArgumentCaptor<CreateVisitDomainRequest> captor = ArgumentCaptor.forClass(CreateVisitDomainRequest.class);
        verify(visitFacade).createVisit(captor.capture());
        CreateVisitDomainRequest write = captor.getValue();
        assertThat(write.fieldId()).isEqualTo(3L);
        assertThat(write.userId()).isEqualTo(USER);
        assertThat(write.cycleId()).isEqualTo(11L);
        assertThat(write.date()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(write.title()).isEqualTo("Conferir a emergência da soja");
        // A chave de envio torna a criação idempotente; a hora do campo fica vazia: agendar não é estar no campo.
        assertThat(write.clientRequestId()).isNotNull();
        assertThat(write.startedAt()).isNull();
        assertThat(saved.message()).contains("agendada", "Talhão 3", "20/11/2026");
        assertThat(saved.link()).isEqualTo("/talhoes/3?aba=visitas");
    }

    @Test
    void scheduleVisit_proposal_endsTheVisitFlow() {
        talhao3WithSeasonInProgress();
        when(resolver.farmNameOf(USER, TALHAO_3)).thenReturn(Optional.empty());
        flow.setFlow(USER, FlowState.VISIT_ACTIVE);

        visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", "Visita técnica", "2026-11-20"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void scheduleVisit_noSeasonInProgress_keepsTheVisitFlowToAskAgain() {
        when(resolver.resolve(USER, "talhão 3")).thenReturn(new FieldNameResolver.Resolution(TALHAO_3, null));
        when(activeCycleLookup.findActiveCycle(3L, USER)).thenReturn(Optional.empty());
        flow.setFlow(USER, FlowState.VISIT_ACTIVE);

        visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", "Visita técnica", "2026-11-20"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.VISIT_ACTIVE);
    }

    @Test
    void scheduleVisit_farmUnknown_stillProposesTheCardWithoutTheFarmLine() {
        talhao3WithSeasonInProgress();
        when(resolver.farmNameOf(USER, TALHAO_3)).thenReturn(Optional.empty());

        visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", "Visita técnica", "2026-11-20"), context);

        assertThat(actions.store.last().summaryLines()).containsExactly("Visita: Visita técnica",
                "Talhão: Talhão 3", "Safra: Soja 2026/27", "Data: 20/11/2026");
    }

    @Test
    void scheduleVisit_fieldWithoutSeasonInProgress_proposesNothing() {
        when(resolver.resolve(USER, "talhão 3")).thenReturn(new FieldNameResolver.Resolution(TALHAO_3, null));
        when(activeCycleLookup.findActiveCycle(3L, USER)).thenReturn(Optional.empty());

        String reply = visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", "Visita técnica", "2026-11-20"),
                context);

        assertThat(reply).contains("não tem safra em andamento");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void scheduleVisit_dateOutsideTheSeason_isRefusedBeforeTheCard() {
        talhao3WithSeasonInProgress();

        String before = visitTools.scheduleVisit(
                new VisitScheduleRequest("talhão 3", "Visita técnica", "2026-08-31"), context);
        String after = visitTools.scheduleVisit(
                new VisitScheduleRequest("talhão 3", "Visita técnica", "2027-04-01"), context);

        assertThat(before).contains("anterior ao início da safra", "01/09/2026");
        assertThat(after).contains("posterior ao fim previsto da safra", "31/03/2027");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void scheduleVisit_invalidDateOrBlankTitle_proposesNothing_andDoesNotEvenLookForTheField() {
        String badDate = visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", "Visita técnica", "20/11/2026"),
                context);
        String blankTitle = visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", "  ", "2026-11-20"),
                context);

        assertThat(badDate).contains("AAAA-MM-DD");
        assertThat(blankTitle).contains("título");
        verifyNoInteractions(resolver);
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void scheduleVisit_titleWithLineBreaks_becomesASingleLineInTheProposal() {
        talhao3WithSeasonInProgress();

        visitTools.scheduleVisit(
                new VisitScheduleRequest("talhão 3", "  Conferir a\n emergência\r\n\tda   soja \n", "2026-11-20"),
                context);

        assertThat(actions.store.last().summaryLines()).contains("Visita: Conferir a emergência da soja");
        actions.service.confirm(actions.store.last().id(), USER);
        ArgumentCaptor<CreateVisitDomainRequest> captor = ArgumentCaptor.forClass(CreateVisitDomainRequest.class);
        verify(visitFacade).createVisit(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Conferir a emergência da soja");
    }

    @Test
    void scheduleVisit_titleOf256Characters_isRefusedWithoutProposing() {
        String reply = visitTools.scheduleVisit(
                new VisitScheduleRequest("talhão 3", "a".repeat(256), "2026-11-20"), context);

        assertThat(reply).contains("255");
        assertThat(actions.store.all()).isEmpty();
        verifyNoInteractions(resolver);
        verify(visitFacade, never()).createVisit(any());
    }

    @Test
    void scheduleVisit_titleOf255CharactersAfterNormalizing_isAccepted() {
        talhao3WithSeasonInProgress();
        // 255 letras com uma quebra de linha no meio e espaços nas pontas: normalizado cabe no limite.
        String title = "  " + "a".repeat(100) + "\n" + "a".repeat(154) + "  ";

        visitTools.scheduleVisit(new VisitScheduleRequest("talhão 3", title, "2026-11-20"), context);

        assertThat(actions.store.all()).hasSize(1);
    }

    // ---------- o contrato dos eventos

    @Test
    void pendingActionEvent_hasTheContractFieldsInOrder_andEscapesQuotes() throws Exception {
        producerTools.createProducer(new ProducerCreationRequest("Ana \"Neca\" Lima", "ana@x.com", "65999998888"), context);

        String json = events.stream().filter(e -> e.contains("pending_action")).findFirst().orElseThrow();
        assertThat(json).startsWith("{\"event\":\"pending_action\",\"id\":\"");
        JsonNode node = JSON.readTree(json);
        assertThat(node.get("type").asText()).isEqualTo("CREATE");
        assertThat(node.get("summary").get(0).asText()).isEqualTo("Produtor: Ana \"Neca\" Lima");
        assertThat(node.has("link")).isTrue();
        assertThat(node.get("link").isNull()).isTrue();
        assertThat(node.get("id").asText()).isEqualTo(actions.store.last().id().toString());
        assertThat(node.get("expiresAt").asText()).isEqualTo("2026-11-16T12:10:00Z");
        assertThat(node.get("requiredInput").asText()).isEqualTo("DOCUMENT");
        assertThat(json).doesNotContain("document\":");
    }

    @Test
    void pendingActionEvent_ofAnActionThatNeedsNoTyping_carriesRequiredInputNull() throws Exception {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");
        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", null, "ana.lima@x.com", null), context);

        JsonNode node = JSON.readTree(events.stream().filter(e -> e.contains("pending_action")).findFirst().orElseThrow());
        assertThat(node.has("requiredInput")).isTrue();
        assertThat(node.get("requiredInput").isNull()).isTrue();
    }

    @Test
    void choicesEvent_listsLabelAndValue() throws Exception {
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of());
        when(producerQuery.listProducers(eq(USER), anyInt()))
                .thenReturn(List.of(Producer.builder().id(1L).name("Ana").build()));

        farmTools.createFarm(new com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmCreationRequest(
                "Esperança", "Sorriso", "MT", "João"), context);

        JsonNode node = JSON.readTree(events.stream().filter(e -> e.contains("\"choices\"")).findFirst().orElseThrow());
        assertThat(node.get("event").asText()).isEqualTo("choices");
        assertThat(node.get("items").get(0).get("label").asText()).isEqualTo("Ana");
        assertThat(node.get("items").get(0).get("value").asText())
                .isEqualTo("Criar a fazenda Esperança em Sorriso (MT) para o produtor \"Ana\"");
    }

    @Test
    void theRequestEndsBetweenTheCheckAndTheSave_nothingIsSavedOrShown_andTheEarlierActionSurvives() {
        producerIsStored("Ana Lima", "ana@x.com", "65999998888");
        ToolContext earlier = new ToolContext(ExtractUtils.toolContext("req-0", USER));
        producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", null, "ana.lima@x.com", null), earlier);
        var earlierAction = actions.store.last();
        events.clear();
        // A ordem ruim: a checagem de "já terminou?" passou e, antes de guardar a proposta, a conversa termina
        // (aba fechada, erro, fim do texto), no meio do trabalho da própria ferramenta.
        when(producerFacade.findProducerById(7L, USER)).thenAnswer(invocation -> {
            bus.complete("req-1");
            return storedProducer.get();
        });

        String reply = producerTools.updateProducer(new ProducerUpdateRequest("Ana Lima", null, "outro@x.com", null),
                context);

        assertThat(reply).contains(Proposals.REQUEST_ENDED);
        assertThat(actions.store.all()).containsExactly(earlierAction);
        assertThat(String.join("|", events)).as("nenhum cartão foi emitido").doesNotContain("pending_action");
        assertThat(actions.service.confirm(earlierAction.id(), USER).status()).isEqualTo(ActionStatus.SAVED);
    }
}
