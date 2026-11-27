package com.safralogic.backend.modules.ai.infrastructure.agent.tools.season;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.cycle.application.facade.SeasonReader;
import com.safralogic.backend.modules.cycle.application.facade.SeasonWriter;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

/** Iniciar a safra e lançar a colheita pelo chat: só propõem, gravam no Confirmar com o dono do contexto. */
class SeasonLaunchToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final SeasonReader reader = mock(SeasonReader.class);
    private final SeasonWriter writer = mock(SeasonWriter.class);
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final SeasonLaunchTools tools = new SeasonLaunchTools(bus, resolver, reader, writer, actions.service);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final AtomicReference<SeasonView> stored = new AtomicReference<>();

    private static Field field(String crop) {
        return Field.builder().id(3L).identification("Talhão Norte").currentCrop(crop)
                .area(new BigDecimal("120.5")).build();
    }

    private static SeasonView season(BigDecimal bags, BigDecimal area, BigDecimal price) {
        return new SeasonView(5L, 3L, "Soja 2026", "SOJA", CycleStatus.ACTIVE, LocalDate.of(2026, 9, 20), bags, area,
                price);
    }

    @BeforeEach
    void setUp() {
        lenient().when(resolver.resolve(USER, "Talhão Norte"))
                .thenReturn(new FieldNameResolver.Resolution(field("SOJA"), null));
        stored.set(season(null, null, null));
        lenient().when(reader.findActiveSeason(3L, USER)).thenAnswer(call -> Optional.of(stored.get()));
        lenient().when(reader.findSeason(5L, USER)).thenAnswer(call -> stored.get());
        lenient().when(writer.recordHarvest(eq(5L), any(), any(), any(), eq(USER))).thenAnswer(call -> {
            stored.set(season(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
            return stored.get();
        });
        lenient().when(writer.restoreHarvest(eq(5L), any(), any(), any(), eq(USER))).thenAnswer(call -> {
            stored.set(season(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
            return stored.get();
        });
    }

    // ---------- iniciar ----------

    @Test
    void start_onlyProposes_andTheConfirmStartsWithTheUserFromTheContext_withoutUndo() {
        when(reader.findActiveSeason(3L, USER)).thenReturn(Optional.empty());
        when(writer.startSeason(3L, USER, null)).thenReturn(season(null, null, null));

        String reply = tools.startSeason("Talhão Norte", null, context);

        verify(writer, never()).startSeason(any(), any(), any());
        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().type()).isEqualTo(ActionType.CREATE);
        assertThat(actions.store.last().summaryLines()).contains("Talhão: Talhão Norte", "Cultura: SOJA");

        var saved = actions.service.confirm(actions.store.last().id(), USER);

        verify(writer).startSeason(3L, USER, null);
        assertThat(saved.undoActionId()).isNull();
    }

    @Test
    void start_withDate_passesTheDate() {
        when(reader.findActiveSeason(3L, USER)).thenReturn(Optional.empty());
        when(writer.startSeason(3L, USER, LocalDate.of(2026, 11, 20))).thenReturn(season(null, null, null));

        tools.startSeason("Talhão Norte", "2026-11-20", context);
        actions.service.confirm(actions.store.last().id(), USER);

        verify(writer).startSeason(3L, USER, LocalDate.of(2026, 11, 20));
    }

    @Test
    void start_badDate_proposesNothing() {
        String reply = tools.startSeason("Talhão Norte", "ontem", context);

        assertThat(reply).contains("data");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void start_withASeasonInProgress_proposesNothing() {
        String reply = tools.startSeason("Talhão Norte", null, context);

        assertThat(reply).contains("já tem a safra");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void start_fieldWithoutCrop_proposesNothing() {
        when(resolver.resolve(USER, "Talhão Norte")).thenReturn(new FieldNameResolver.Resolution(field(" "), null));
        when(reader.findActiveSeason(3L, USER)).thenReturn(Optional.empty());

        String reply = tools.startSeason("Talhão Norte", null, context);

        assertThat(reply).contains("cultura");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void start_fieldNotFound_offersButtons_andProposesNothing() {
        when(resolver.resolve(USER, "Talhão 9")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Talhão 9' não encontrado para este usuário.", List.of("Talhão Norte")));

        tools.startSeason("Talhão 9", null, context);

        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\""));
        assertThat(actions.store.all()).isEmpty();
        verify(writer, never()).startSeason(any(), any(), any());
    }

    @Test
    void start_anotherUsersField_isNotFound_noProposalAndNoWrite() {
        when(reader.findActiveSeason(3L, USER)).thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                "Talhão não encontrado", 3L));

        String reply = tools.startSeason("Talhão Norte", null, context);

        assertThat(reply).contains("Talhão não encontrado");
        assertThat(actions.store.all()).isEmpty();
        verify(writer, never()).startSeason(any(), any(), any());
    }

    @Test
    void start_theProposalOfOneUserCannotBeConfirmedByAnother() {
        when(reader.findActiveSeason(3L, USER)).thenReturn(Optional.empty());
        tools.startSeason("Talhão Norte", null, context);

        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> actions.service.confirm(actions.store.last().id(), "kc-outro"))
                .isInstanceOf(PendingActionNotFoundException.class);
        verify(writer, never()).startSeason(any(), any(), any());
    }

    // ---------- colheita ----------

    @Test
    void harvest_onlyProposes_showsTheWholeFieldAsTheArea_andTheConfirmWrites() {
        String reply = tools.recordHarvest("Talhão Norte", new BigDecimal("7200"), null, new BigDecimal("118.50"),
                context);

        verify(writer, never()).recordHarvest(any(), any(), any(), any(), any());
        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().summaryLines()).contains("Safra: Soja 2026 no talhão Talhão Norte",
                "Sacas colhidas (60 kg): (vazio) → 7.200", "Área colhida (ha): (vazio) → 120,5",
                "Preço da saca (R$): (vazio) → 118,5");

        actions.service.confirm(actions.store.last().id(), USER);

        verify(writer).recordHarvest(5L, new BigDecimal("7200"), new BigDecimal("120.5"), new BigDecimal("118.50"),
                USER);
    }

    @Test
    void harvest_undoPutsTheExactPreviousFiguresBack_includingNoHarvest() {
        tools.recordHarvest("Talhão Norte", new BigDecimal("7200"), null, null, context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        var undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        verify(writer).restoreHarvest(5L, null, null, null, USER);
        assertThat(stored.get().harvestedBags()).isNull();
        assertThat(stored.get().harvestedAreaHectares()).isNull();
    }

    @Test
    void harvest_undoAfterTheHarvestChangedElsewhere_failsAndWritesNothing() {
        tools.recordHarvest("Talhão Norte", new BigDecimal("7200"), null, null, context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);
        stored.set(season(new BigDecimal("7300"), new BigDecimal("120.5"), null));

        var undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        verify(writer, never()).restoreHarvest(any(), any(), any(), any(), any());
    }

    @Test
    void harvest_correctingAnExistingHarvest_showsBeforeAndAfter_andKeepsWhatWasNotAsked() {
        stored.set(season(new BigDecimal("7000"), new BigDecimal("120.5"), new BigDecimal("110")));

        tools.recordHarvest("Talhão Norte", new BigDecimal("7200"), null, null, context);

        assertThat(actions.store.last().summaryLines()).contains("Sacas colhidas (60 kg): 7.000 → 7.200")
                .noneMatch(line -> line.startsWith("Preço") || line.startsWith("Área"));
        actions.service.confirm(actions.store.last().id(), USER);
        verify(writer).recordHarvest(5L, new BigDecimal("7200"), new BigDecimal("120.5"), new BigDecimal("110"), USER);
    }

    @Test
    void harvest_sameFigures_proposesNothing() {
        stored.set(season(new BigDecimal("7200"), new BigDecimal("120.5"), null));

        String reply = tools.recordHarvest("Talhão Norte", new BigDecimal("7200.00"), null, null, context);

        assertThat(reply).contains("Nada para alterar");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void harvest_invalidFigures_areRefusedBeforeTouchingTheFacade() {
        tools.recordHarvest("Talhão Norte", new BigDecimal("-1"), null, null, context);
        tools.recordHarvest("Talhão Norte", null, null, null, context);
        tools.recordHarvest("Talhão Norte", BigDecimal.TEN, BigDecimal.ZERO, null, context);
        tools.recordHarvest("Talhão Norte", BigDecimal.TEN, null, new BigDecimal("70.123"), context);

        assertThat(actions.store.all()).isEmpty();
        verify(reader, never()).findActiveSeason(any(), any());
    }

    @Test
    void harvest_withoutASeasonInProgress_saysSo() {
        when(reader.findActiveSeason(3L, USER)).thenReturn(Optional.empty());

        String reply = tools.recordHarvest("Talhão Norte", BigDecimal.TEN, null, null, context);

        assertThat(reply).contains("não tem safra em andamento");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void harvest_anotherUsersField_isNotFound_noProposalAndNoWrite() {
        when(reader.findActiveSeason(3L, USER)).thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                "Talhão não encontrado", 3L));

        String reply = tools.recordHarvest("Talhão Norte", BigDecimal.TEN, null, null, context);

        assertThat(reply).contains("Talhão não encontrado");
        assertThat(actions.store.all()).isEmpty();
        verify(writer, never()).recordHarvest(any(), any(), any(), any(), any());
    }
}
