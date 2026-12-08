package com.safralogic.backend.modules.ai.infrastructure.agent.tools.season;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.FieldSeasonResultReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.domain.entity.Field;

/** Resultado da safra pelo chat: texto direto ao usuário, números da fachada, escolha quando há mais de uma safra. */
class SeasonToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final FieldSeasonResultReader cycles = mock(FieldSeasonResultReader.class);
    private final SeasonTools tools = new SeasonTools(resolver, cycles, new SeasonResultFormatter(), bus);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();

    private static Cycle season(long id, String name, CycleStatus status) {
        return Cycle.builder().id(id).name(name).culture("Soja").status(status)
                .startDate(LocalDate.of(2025, 10, 1)).build();
    }

    private void fieldIsFound() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(resolver.labelOf(USER, field)).thenReturn("Talhão 1");
    }

    private void resultOf(Cycle cycle) {
        when(cycles.findResult(cycle.getId(), USER)).thenReturn(new CycleSeasonResult(cycle,
                SeasonResult.calculate(new BigDecimal("15339.50"), 0, BigDecimal.TEN, new BigDecimal("500"),
                        new BigDecimal("70"), null)));
    }

    @Test
    void theToolAnswersDirectlyToTheUser_withoutTheModelRewritingNumbers() throws Exception {
        Tool tool = SeasonTools.class.getMethod("getSeasonResult", String.class, String.class, ToolContext.class)
                .getAnnotation(Tool.class);

        assertThat(tool.returnDirect()).isTrue();
    }

    @Test
    void singleSeason_returnsTheFormattedResult_withTheNumbersOfTheFacade() {
        fieldIsFound();
        Cycle only = season(1L, "Safra Soja 2025/26", CycleStatus.COMPLETED);
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of(only));
        resultOf(only);

        String text = tools.getSeasonResult("Talhão 1", null, context);

        assertThat(text).contains("Resultado da safra — Safra Soja 2025/26 (Talhão 1)").contains("R$ 15.339,50");
        assertThat(events).containsExactly(ToolCalls.event("tool_start", AssistantTool.GET_SEASON_RESULT),
                ToolCalls.event("tool_done", AssistantTool.GET_SEASON_RESULT));
    }

    @Test
    void severalSeasons_offersThemAsButtons_andDoesNotGuess() {
        fieldIsFound();
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of(season(2L, "Safra 25/26", CycleStatus.ACTIVE),
                season(1L, "Safra 24/25", CycleStatus.COMPLETED)));

        String text = tools.getSeasonResult("Talhão 1", null, context);

        assertThat(text).contains("tem 2 safras").contains("Qual você quer ver?");
        verify(cycles, never()).findResult(any(), any());
        assertThat(events).contains("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Safra 25/26\",\"value\":\"Resultado da safra Safra 25/26 do talhão Talhão 1\",\"detail\":\"Em andamento\"},"
                + "{\"label\":\"Safra 24/25\",\"value\":\"Resultado da safra Safra 24/25 do talhão Talhão 1\",\"detail\":\"Encerrada\"}]}");
    }

    @Test
    void severalSeasons_ofAFieldRepeatedInTwoFarms_carryTheFarmInLabelAndValue_soTheClickDoesNotLoop() {
        when(resolver.resolve(USER, "Talhão 1, fazenda Boa Vista"))
                .thenReturn(new FieldNameResolver.Resolution(field, null));
        when(resolver.labelOf(USER, field)).thenReturn("Talhão 1, fazenda Boa Vista");
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of(season(2L, "Safra 25/26", CycleStatus.ACTIVE),
                season(1L, "Safra 24/25", CycleStatus.COMPLETED)));

        tools.getSeasonResult("Talhão 1, fazenda Boa Vista", null, context);

        // O valor volta como mensagem do chat: carrega a fazenda, e o resolvedor aceita esse texto de volta.
        assertThat(events).contains("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Safra 25/26\",\"value\":\"Resultado da safra Safra 25/26 do talhão Talhão 1, fazenda Boa Vista\",\"detail\":\"Em andamento\"},"
                + "{\"label\":\"Safra 24/25\",\"value\":\"Resultado da safra Safra 24/25 do talhão Talhão 1, fazenda Boa Vista\",\"detail\":\"Encerrada\"}]}");
    }

    @Test
    void technicalFailure_neverReachesTheChatWithItsRawMessage() {
        fieldIsFound();
        when(cycles.listCyclesByField(3L, USER))
                .thenThrow(new IllegalStateException("could not execute statement [jdbc:postgresql://db-interno:5432/safra]"));

        String text = tools.getSeasonResult("Talhão 1", null, context);

        // returnDirect: este texto é o que a pessoa lê.
        assertThat(text).isEqualTo("Erro ao consultar o resultado da safra. Tente novamente em instantes.");
        assertThat(text).doesNotContain("jdbc").doesNotContain("db-interno");
    }

    @Test
    void businessFailure_keepsItsReason_withoutTheInternalId() {
        fieldIsFound();
        when(cycles.listCyclesByField(3L, USER)).thenThrow(
                new com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException(
                        com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode.CYCLE_NOT_FOUND,
                        "Safra não encontrada: cycleId=99", 99L));

        String text = tools.getSeasonResult("Talhão 1", null, context);

        assertThat(text).startsWith("Erro ao consultar o resultado da safra: ").doesNotContain("99");
    }

    @Test
    void severalSeasons_withTheNamePicked_returnsThatResult() {
        fieldIsFound();
        Cycle current = season(2L, "Safra 25/26", CycleStatus.ACTIVE);
        Cycle old = season(1L, "Safra 24/25", CycleStatus.COMPLETED);
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of(current, old));
        resultOf(old);

        String text = tools.getSeasonResult("Talhão 1", "Safra 24/25", context);

        assertThat(text).contains("Safra 24/25");
        verify(cycles).findResult(1L, USER);
        verify(cycles, never()).findResult(2L, USER);
    }

    @Test
    void fieldWithoutSeasons_saysSo() {
        fieldIsFound();
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of());

        assertThat(tools.getSeasonResult("Talhão 1", null, context))
                .isEqualTo("O talhão Talhão 1 ainda não tem safra. Para começar uma, peça: \"Inicie a safra do "
                        + "talhão Talhão 1\".");
        assertThat(events).noneMatch(event -> event.contains("\"event\":\"choices\""));
    }

    /** O modelo escreve o nome da safra com ou sem acento: a escolha vale do mesmo jeito, sem voltar aos botões. */
    @Test
    void severalSeasons_theNamePickedWithoutTheAccent_stillReturnsThatResult() {
        fieldIsFound();
        Cycle summer = season(2L, "Safra Verão 25/26", CycleStatus.ACTIVE);
        Cycle winter = season(1L, "Safrinha Inverno", CycleStatus.COMPLETED);
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of(summer, winter));
        resultOf(summer);

        String text = tools.getSeasonResult("Talhão 1", "safra verao 25/26", context);

        assertThat(text).contains("Safra Verão 25/26");
        verify(cycles).findResult(2L, USER);
        assertThat(events).noneMatch(event -> event.contains("\"event\":\"choices\""));
    }

    @Test
    void unknownField_offersTheUsersFieldsAsButtons() {
        when(resolver.resolve(USER, "Pivô")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Pivô' não encontrado para este usuário.", List.of("Talhão 1")));

        String text = tools.getSeasonResult("Pivô", null, context);

        assertThat(text).contains("Qual talhão");
        assertThat(events).contains("{\"event\":\"choices\",\"items\":[{\"label\":\"Talhão 1\",\"value\":\"Mostrar o resultado da safra do \\\"Talhão 1\\\"\"}]}");
        verify(cycles, never()).listCyclesByField(any(), any());
    }

    @Test
    void fieldNotFoundAndNothingToOffer_returnsTheNoticeAsError() {
        when(resolver.resolve(USER, "Pivô")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Pivô' não encontrado para este usuário."));

        assertThat(tools.getSeasonResult("Pivô", null, context)).contains("não encontrado");
        assertThat(events).last().isEqualTo(ToolCalls.event("tool_error", AssistantTool.GET_SEASON_RESULT));
    }

    @Test
    void twoSeasonsWithTheSameName_getUniqueLabels_andTheLabelPicksExactlyOne() {
        fieldIsFound();
        Cycle first = Cycle.builder().id(1L).name("Safra Soja").culture("Soja").status(CycleStatus.COMPLETED)
                .startDate(LocalDate.of(2024, 10, 1)).build();
        Cycle second = Cycle.builder().id(2L).name("Safra Soja").culture("Soja").status(CycleStatus.ACTIVE)
                .startDate(LocalDate.of(2025, 10, 1)).build();
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of(first, second));
        resultOf(second);

        tools.getSeasonResult("Talhão 1", null, context);

        assertThat(events).anyMatch(e -> e.contains("\"label\":\"Safra Soja, iniciada em 01/10/2024\"")
                && e.contains("\"detail\":\"Encerrada\"")
                && e.contains("\"label\":\"Safra Soja, iniciada em 01/10/2025\"")
                && e.contains("\"detail\":\"Em andamento\"")
                && e.contains("\"value\":\"Resultado da safra Safra Soja, iniciada em 01/10/2025 do talhão Talhão 1\""));

        String text = tools.getSeasonResult("Talhão 1", "Safra Soja, iniciada em 01/10/2025", context);

        assertThat(text).contains("Resultado da safra");
        verify(cycles).findResult(2L, USER);
    }

    @Test
    void aFieldNameFromTheModel_neverBecomesAClickableLinkInTheDirectAnswer() {
        when(resolver.resolve(USER, "[Abra aqui](https://phish)")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão '[Abra aqui](https://phish)' não encontrado para este usuário.", List.of()));

        String text = tools.getSeasonResult("[Abra aqui](https://phish)", null, context);

        assertThat(text).doesNotContain("[Abra aqui](").contains("\\[Abra aqui\\]\\(https\\://phish\\)");
    }

    @Test
    void aFieldNameWithMarkdown_isEscapedWhenTheFieldHasNoSeason() {
        Field hostile = Field.builder().id(3L).identification("[x](https://phish)").build();
        when(resolver.resolve(USER, "x")).thenReturn(new FieldNameResolver.Resolution(hostile, null));
        when(resolver.labelOf(USER, hostile)).thenReturn("[x](https://phish)");
        when(cycles.listCyclesByField(3L, USER)).thenReturn(List.of());

        assertThat(tools.getSeasonResult("x", null, context)).doesNotContain("[x](");
    }
    @Test
    void getSeasonResult_calledWithoutTheField_showsTheFieldsAsButtons_andReadsNothing() {
        when(resolver.resolve(USER, null)).thenReturn(new FieldNameResolver.Resolution(null,
                "Qual talhão você quer usar?", List.of("Talhão 1", "Talhão 2")));

        String text = tools.getSeasonResult(null, null, context);

        assertThat(text).contains("Qual talhão");
        assertThat(events).contains("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Talhão 1\",\"value\":\"Mostrar o resultado da safra do \\\"Talhão 1\\\"\"},"
                + "{\"label\":\"Talhão 2\",\"value\":\"Mostrar o resultado da safra do \\\"Talhão 2\\\"\"}]}");
        verify(cycles, never()).listCyclesByField(any(), any());
    }
}
