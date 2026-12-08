package com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitScheduleRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.VisitSearchResult;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * O botão de escolha de talhão leva o pedido inteiro, não só o rótulo, e a ferramenta chamada sem o nome mostra os
 * talhões da pessoa em botões, sem gravar nada.
 */
class VisitToolsTest {

    private static final String USER = "kc-dono";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private final FieldLister fieldLister = mock(FieldLister.class);
    private final FieldNameResolver resolver = new FieldNameResolver(fieldLister, mock(FarmReader.class));
    private final VisitModuleFacade visitFacade = mock(VisitModuleFacade.class);
    private final ActiveCycleLookup activeCycleLookup = mock(ActiveCycleLookup.class);
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final VisitTools tools = new VisitTools(visitFacade, resolver, bus, actions.service, activeCycleLookup,
            new FlowStateService());

    private static Field field(long id, String name) {
        return Field.builder().id(id).farmId(1L).identification(name).build();
    }

    private JsonNode lastChoices() {
        try {
            return JSON.readTree(events.stream().filter(e -> e.contains("\"choices\"")).reduce((x, y) -> y)
                    .orElseThrow());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void listVisitsByField_severalMatches_buttonValueIsTheWholeRequest() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(1, "Talhão 01"), field(2, "Talhão 011")));

        tools.listVisitsByField("Talhão 0", context);

        JsonNode items = lastChoices().get("items");
        assertThat(items.get(0).get("label").asText()).isEqualTo("Talhão 01");
        assertThat(items.get(0).get("value").asText()).isEqualTo("Listar as visitas do \"Talhão 01\"");
        assertThat(items.get(1).get("value").asText()).isEqualTo("Listar as visitas do \"Talhão 011\"");
    }

    /** O talhão existe e não tem visita: o modelo recebe a frase do vazio e o próximo passo, sem botões. */
    @Test
    void listVisitsByField_existingFieldWithoutVisits_saysSoWithTheNextStep_withoutButtons() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(7, "Talhao Guerra"), field(8, "Talhão Sede")));
        when(visitFacade.listByField(org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(USER))).thenReturn(org.springframework.data.domain.Page.empty());

        VisitSearchResult result = tools.listVisitsByField("Talhão Guerra", context);

        assertThat(result.visits()).isEmpty();
        assertThat(result.note()).isEqualTo("O talhão Talhao Guerra ainda não tem visitas técnicas. Para agendar a "
                + "primeira, peça: \"Agende uma visita no talhão Talhao Guerra\".");
        assertThat(events).noneMatch(event -> event.contains("\"choices\""));
    }

    /** Várias visitas do talhão: o quadro de botões com o pedido da pessoa; o clique de volta não o mostra de novo. */
    @Test
    void listVisitsByField_severalVisits_offersEachAsAButtonWithTheWholeRequest_andTheClickDoesNotLoop() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(7, "Talhao Guerra"), field(8, "Talhão Sede")));
        com.safralogic.backend.modules.visit.domain.entity.Visit first = com.safralogic.backend.modules.visit.domain.entity.Visit
                .builder().id(1L).title("Vistoria do plantio").date(java.time.LocalDate.of(2026, 11, 20)).build();
        com.safralogic.backend.modules.visit.domain.entity.Visit second = com.safralogic.backend.modules.visit.domain.entity.Visit
                .builder().id(2L).title("Pragas").date(java.time.LocalDate.of(2026, 11, 25)).build();
        when(visitFacade.listByField(org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(USER)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(first, second)));
        String clicked = "Visita Pragas de 25/11/2026 do talhão Talhao Guerra: edite a visita do talhão Guerra";

        tools.listVisitsByField("Talhao Guerra",
                new ToolContext(ExtractUtils.toolContext("req-1", USER, "edite a visita do talhão Guerra")));

        assertThat(events.stream().filter(e -> e.contains("\"choices\"")).count()).isEqualTo(1);
        assertThat(events).anyMatch(event -> event.contains("\"label\":\"Pragas\"")
                && event.contains("\"detail\":\"25/11/2026\"") && event.contains("\"value\":\"" + clicked + "\""));

        VisitSearchResult again = tools.listVisitsByField("Talhao Guerra",
                new ToolContext(ExtractUtils.toolContext("req-1", USER, clicked)));

        assertThat(again.visits()).hasSize(2);
        assertThat(events.stream().filter(e -> e.contains("\"choices\"")).count()).isEqualTo(1);
    }

    @Test
    void listVisitsByField_calledWithoutTheName_showsTheFieldsAsButtons() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(1, "Talhão 01"), field(2, "Talhão 02")));

        tools.listVisitsByField(null, context);

        JsonNode items = lastChoices().get("items");
        assertThat(items).hasSize(2);
        assertThat(items.get(1).get("value").asText()).isEqualTo("Listar as visitas do \"Talhão 02\"");
        verifyNoInteractions(visitFacade);
    }

    @Test
    void scheduleVisit_calledWithoutTheName_showsButtonsWithTitleAndDate_andSavesNothing() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(1, "Talhão 01"), field(2, "Talhão 02")));

        String reply = tools.scheduleVisit(new VisitScheduleRequest(null, "Conferir a emergência", "2026-12-03"),
                context);

        assertThat(reply).contains("botões").contains("Nada foi gravado").doesNotContain("''");
        JsonNode items = lastChoices().get("items");
        assertThat(items.get(0).get("label").asText()).isEqualTo("Talhão 01");
        assertThat(items.get(0).get("value").asText())
                .isEqualTo("Agendar a visita \"Conferir a emergência\" no \"Talhão 01\" para 03/12/2026");
        assertThat(actions.store.all()).isEmpty();
        verify(activeCycleLookup, never()).findActiveCycle(any(), any());
        verifyNoInteractions(visitFacade);
    }

    @Test
    void scheduleVisit_titleWithQuotes_doesNotBreakTheRequestDelimiter() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(1, "Talhão 01"), field(2, "Talhão 02")));

        tools.scheduleVisit(new VisitScheduleRequest(null, "Ver o \"mato\" alto", "2026-12-03"), context);

        assertThat(lastChoices().get("items").get(0).get("value").asText())
                .isEqualTo("Agendar a visita \"Ver o 'mato' alto\" no \"Talhão 01\" para 03/12/2026");
    }

    @Test
    void scheduleVisit_blankNameWithASingleField_usesItWithoutAsking() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(1, "Talhão 01")));
        when(activeCycleLookup.findActiveCycle(1L, USER)).thenReturn(Optional.empty());

        String reply = tools.scheduleVisit(new VisitScheduleRequest("  ", "Conferir", "2026-12-03"), context);

        assertThat(events).noneMatch(event -> event.contains("\"choices\""));
        assertThat(reply).contains("não tem safra em andamento");
    }

    @Test
    void scheduleVisit_withoutAUserInTheContext_failsBeforeAnyLookup() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.scheduleVisit(new VisitScheduleRequest(null, "x", "2026-12-03"), withoutUser))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(fieldLister);
    }
}
