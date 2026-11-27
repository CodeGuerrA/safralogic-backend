package com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.facade.VisitFinalizer;
import com.safralogic.backend.modules.visit.application.facade.VisitReopener;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

/** Finalizar a visita pelo chat: só propõe, finaliza no Confirmar com o dono do contexto e o Desfazer reabre. */
class VisitFinalizeToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final VisitFinalizer finalizer = mock(VisitFinalizer.class);
    private final VisitReopener reopener = mock(VisitReopener.class);
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final VisitFinalizeTools tools = new VisitFinalizeTools(bus, finalizer, reopener, actions.service);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final AtomicReference<Visit> stored = new AtomicReference<>();

    private static Visit visit(VisitStatus status, LocalTime end) {
        return Visit.builder().id(4L).fieldId(3L).title("Conferir emergência").date(LocalDate.of(2026, 11, 20))
                .status(status).endDate(end == null ? null : LocalDate.of(2026, 11, 20)).endTime(end).build();
    }

    private void theVisitIsOpen() {
        stored.set(visit(VisitStatus.OPEN, null));
        when(finalizer.findById(4L, USER)).thenAnswer(call -> stored.get());
        when(finalizer.finalizeVisit(any(FinalizeVisitDomainRequest.class), eq(USER))).thenAnswer(call -> {
            stored.set(visit(VisitStatus.FINALIZED, LocalTime.of(10, 0)));
            return stored.get();
        });
    }

    @Test
    void finalize_onlyProposes_andTheConfirmFinalizesWithTheUserFromTheContext() {
        theVisitIsOpen();

        String reply = tools.finalizeVisit(4L, context);

        verify(finalizer, never()).finalizeVisit(any(), any());
        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().type()).isEqualTo(ActionType.UPDATE);
        assertThat(actions.store.last().summaryLines()).contains("Visita: Conferir emergência", "Data: 20/11/2026");

        var saved = actions.service.confirm(actions.store.last().id(), USER);

        verify(finalizer).finalizeVisit(new FinalizeVisitDomainRequest(4L), USER);
        assertThat(saved.undoActionId()).isNotNull();
    }

    @Test
    void finalize_aVisitAlreadyFinalized_proposesNothing() {
        stored.set(visit(VisitStatus.FINALIZED, LocalTime.of(9, 0)));
        when(finalizer.findById(4L, USER)).thenAnswer(call -> stored.get());

        assertThat(tools.finalizeVisit(4L, context)).contains("já está finalizada");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void finalize_anotherAccountsVisit_isNotFound_andProposesNothing() {
        when(finalizer.findById(4L, USER)).thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND,
                "Fazenda não encontrada", 3L));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> tools.finalizeVisit(4L, context))
                .isInstanceOf(FarmNotFoundException.class);
        assertThat(actions.store.all()).isEmpty();
        verify(finalizer, never()).finalizeVisit(any(), any());
    }

    @Test
    void finalize_undoReopensTheVisit_whileItIsTheSameFinalization() {
        theVisitIsOpen();
        tools.finalizeVisit(4L, context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        var undone = actions.service.undo(saved.undoActionId(), USER);

        verify(reopener).reopenVisit(4L, USER, LocalDate.of(2026, 11, 20), LocalTime.of(10, 0));
        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
    }

    @Test
    void finalize_undoAfterTheVisitChanged_failsAndReopensNothing() {
        theVisitIsOpen();
        tools.finalizeVisit(4L, context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);
        // O caso de uso confere o fim com a visita travada e recusa se outra edição mexeu nela.
        when(reopener.reopenVisit(any(), any(), any(), any()))
                .thenThrow(new VisitBusinessException(VisitErrorCode.VISIT_FINISH_CHANGED, "mudou"));

        var undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
    }
}
