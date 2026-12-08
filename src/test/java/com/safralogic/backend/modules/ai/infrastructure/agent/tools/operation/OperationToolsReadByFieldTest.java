package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationDetailsToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationSearchResult;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationAssistantAccess;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/**
 * As operações de um talhão pelo nome. A busca do módulo de operações é {@code LOWER(nome) LIKE '%texto%'}: diferencia
 * acento ("Talhão Guerra" não acha "Talhao Guerra") e mistura talhões ("Talhão 1" traz o "Talhão 10"). O talhão sai do
 * resolvedor, sem acento e sem mistura, e a lista é só a dele.
 */
class OperationToolsReadByFieldTest {

    private static final String USER = "kc-dono";

    private final FieldLister fieldLister = mock(FieldLister.class);
    private final FarmReader farmReader = mock(FarmReader.class);
    private final OperationAssistantAccess operations = mock(OperationAssistantAccess.class);
    private final List<String> events = new java.util.ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final OperationTools tools = new OperationTools(bus, operations,
            new FieldNameResolver(fieldLister, farmReader), mock(ActiveCycleLookup.class), mock(OwnedFieldFinder.class),
            mock(ActionProposer.class), mock(FlowCloser.class), Clock.systemDefaultZone());
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private static Field field(long id, long farmId, String name) {
        return Field.builder().id(id).farmId(farmId).identification(name).build();
    }

    private static OperationResponseDetails op(String type, String fieldName, String farmName) {
        return new OperationResponseDetails(type, LocalDate.of(2026, 11, 20), LocalTime.of(8, 0), "Pendente", fieldName,
                farmName, "Rio Verde", "GO", "Ana");
    }

    @BeforeEach
    void ownerHasFields() {
        when(fieldLister.listFields(USER)).thenReturn(List.of(field(7, 1, "Talhao Guerra"), field(1, 1, "Talhão 1"),
                field(10, 1, "Talhão 10"), field(20, 2, "Talhão 1")));
        when(farmReader.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Boa Vista").build());
        when(farmReader.findFarmById(2L, USER)).thenReturn(Farm.builder().id(2L).name("Esperança").build());
    }

    @Test
    void listOperationsByFieldName_nameWithTheAccentTheDatabaseDoesNotHave_stillListsTheFieldsOperations() {
        when(operations.listByFieldName("Talhao Guerra", USER))
                .thenReturn(List.of(op("Plantio", "Talhao Guerra", "Boa Vista")));

        List<OperationDetailsToolResult> found = tools.listOperationsByFieldName("Talhão Guerra", context).operations();

        assertThat(found).hasSize(1);
    }

    @Test
    void listOperationsByFieldName_onlyTheChosenField_neverTheOnesWhoseNameContainsIt() {
        when(operations.listByFieldName("Talhão 1", USER)).thenReturn(List.of(op("Plantio", "Talhão 1", "Boa Vista"),
                op("Colheita", "Talhão 10", "Boa Vista"), op("Calagem", "Talhão 1", "Esperança")));

        List<OperationDetailsToolResult> found = tools.listOperationsByFieldName("Talhão 1, fazenda Boa Vista", context)
                .operations();

        assertThat(found).hasSize(1);
    }

    @Test
    void searchPendingOperationsByField_nameWithoutTheAccent_findsTheFieldsPendingOperations() {
        when(operations.listPendingByFieldName("Talhao Guerra", USER)).thenReturn(
                List.of(new OperationAIPendingResponse(5L, "Plantio", LocalDate.of(2026, 11, 20), null, "Talhao Guerra")));

        List<OperationAIPendingResponse> found = tools.searchPendingOperationsByField("talhão guerra", context).operations();

        assertThat(found).extracting(OperationAIPendingResponse::id).containsExactly(5L);
    }

    @Test
    void searchPendingOperationsByField_dropsTheFieldsWhoseNameOnlyContainsTheChosenOne() {
        when(operations.listPendingByFieldName("Talhão 10", USER)).thenReturn(List.of(
                new OperationAIPendingResponse(5L, "Plantio", LocalDate.of(2026, 11, 20), null, "Talhão 10")));
        when(operations.listPendingByFieldName("Talhão 1", USER)).thenReturn(List.of(
                new OperationAIPendingResponse(6L, "Plantio", LocalDate.of(2026, 11, 20), null, "Talhão 1"),
                new OperationAIPendingResponse(5L, "Plantio", LocalDate.of(2026, 11, 20), null, "Talhão 10")));

        assertThat(tools.searchPendingOperationsByField("Talhão 1, fazenda Boa Vista", context).operations())
                .extracting(OperationAIPendingResponse::id).containsExactly(6L);
    }
    private static ToolContext saying(String message) {
        return new ToolContext(ExtractUtils.toolContext("req-1", USER, message));
    }

    private long choicesShown() {
        return events.stream().filter(event -> event.contains("\"event\":\"choices\"")).count();
    }

    /**
     * Várias operações pendentes para reagendar ou concluir: o quadro de botões, cada um com a operação (tipo, data e
     * hora, talhão) e o pedido da pessoa. O valor do botão, de volta como mensagem, não mostra o quadro de novo.
     */
    @Test
    void searchPendingOperationsByField_severalPending_offersEachAsAButtonWithTheWholeRequest_andTheClickDoesNotLoop() {
        when(operations.listPendingByFieldName("Talhao Guerra", USER)).thenReturn(List.of(
                new OperationAIPendingResponse(5L, "Plantio", LocalDate.of(2026, 11, 20), LocalTime.of(8, 0), "Talhao Guerra"),
                new OperationAIPendingResponse(6L, "Plantio", LocalDate.of(2026, 11, 22), null, "Talhao Guerra")));

        tools.searchPendingOperationsByField("Talhao Guerra", saying("Conclua o plantio do talhão Guerra."));

        assertThat(choicesShown()).isEqualTo(1);
        String clicked = "Plantio de 20/11/2026 às 08:00 no talhão Talhao Guerra: Conclua o plantio do talhão Guerra";
        assertThat(events).anyMatch(event -> event.contains("\"label\":\"Plantio de 20/11/2026 às 08:00\"")
                && event.contains("\"value\":\"" + clicked + "\"")
                && event.contains("\"value\":\"Plantio de 22/11/2026 no talhão Talhao Guerra: Conclua o plantio do talhão Guerra\""));

        List<OperationAIPendingResponse> again = tools.searchPendingOperationsByField("Talhao Guerra", saying(clicked))
                .operations();

        assertThat(again).hasSize(2);
        assertThat(choicesShown()).isEqualTo(1);
    }

    @Test
    void searchPendingOperationsByField_onePending_showsNoButtons() {
        when(operations.listPendingByFieldName("Talhao Guerra", USER)).thenReturn(List.of(
                new OperationAIPendingResponse(5L, "Plantio", LocalDate.of(2026, 11, 20), LocalTime.of(8, 0), "Talhao Guerra")));

        tools.searchPendingOperationsByField("Talhao Guerra", saying("conclua o plantio do talhão Guerra"));

        assertThat(choicesShown()).isZero();
    }

    // ---------- sem o talhão: os talhões viram botões, nunca a pergunta em texto

    /** "Quais as operações?" sem o talhão: os talhões em botões, cada um já pedindo as operações dele. */
    @Test
    void listOperationsByFieldName_withoutTheField_showsTheFieldsAsButtons_andNoList() {
        OperationSearchResult<OperationDetailsToolResult> result = tools.listOperationsByFieldName(null, context);

        assertThat(result.operations()).isEmpty();
        assertThat(result.note()).isNotBlank();
        assertThat(choicesShown()).isEqualTo(1);
        assertThat(events).anyMatch(event -> event.contains("\"value\":\"Liste as operações do \\\"Talhão 10\\\"\""));
    }

    /** Sem o talhão, no meio de um pedido ("reagende o plantio"): cada botão leva o pedido da pessoa e o talhão. */
    @Test
    void searchPendingOperationsByField_withoutTheField_eachFieldButtonCarriesTheRequest() {
        OperationSearchResult<OperationAIPendingResponse> result = tools.searchPendingOperationsByField(null,
                saying("Reagende o plantio para amanhã."));

        assertThat(result.operations()).isEmpty();
        assertThat(result.note()).isNotBlank();
        assertThat(choicesShown()).isEqualTo(1);
        assertThat(events).anyMatch(event -> event.contains(
                "\"value\":\"Reagende o plantio para amanhã no \\\"Talhão 10\\\"\""));
    }

    @Test
    void searchPendingOperationsByField_withoutTheFieldNorTheRequest_eachButtonListsThePendingOnes() {
        tools.searchPendingOperationsByField(null, context);

        assertThat(events).anyMatch(event -> event.contains(
                "\"value\":\"Liste as operações pendentes do \\\"Talhão 10\\\"\""));
    }

    /** Nome que não existe: os talhões da pessoa em botões, nunca a busca solta do módulo (LIKE), que mistura talhões. */
    @Test
    void listOperationsByFieldName_unknownField_offersTheFields_withoutTheLooseSearch() {
        OperationSearchResult<OperationDetailsToolResult> result = tools.listOperationsByFieldName("Pivô", context);

        assertThat(result.operations()).isEmpty();
        assertThat(result.note()).contains("botões");
        assertThat(choicesShown()).isEqualTo(1);
        verify(operations, never()).listByFieldName("Pivô", USER);
    }
}
