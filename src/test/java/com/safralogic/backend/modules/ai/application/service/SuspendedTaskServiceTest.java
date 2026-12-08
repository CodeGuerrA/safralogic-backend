package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.port.SuspendedTaskNotice;
import com.safralogic.backend.modules.ai.application.port.SuspendedTaskStore;
import com.safralogic.backend.modules.ai.application.port.TaskSnapshotter;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.domain.port.PendingActionQuery;

import reactor.core.publisher.Mono;

class SuspendedTaskServiceTest {

    private final TaskSnapshotter snapshotter = mock(TaskSnapshotter.class);
    private final SuspendedTaskStore store = mock(SuspendedTaskStore.class);
    private final PendingActionQuery pending = mock(PendingActionQuery.class);
    private final SuspendedTaskNotice notice = mock(SuspendedTaskNotice.class);
    private final SuspendedTaskService service = new SuspendedTaskService(snapshotter, store, pending, notice);

    private static SuspendedTask task(List<CollectedItem> collected) {
        return new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD, "Cadastro do talhão", collected,
                List.of("Área", "Cultura"));
    }

    @Test
    void suspendIfPending_nonCollectionFlow_storesNothing() {
        service.suspendIfPending("u1", FlowState.SEASON_ACTIVE, RouteDecision.SEASON_RESULT).block();

        verifyNoInteractions(snapshotter);
        verify(store, never()).put(any(), any());
    }

    @Test
    void suspendIfPending_confirmCardOpen_storesNothing() {
        when(pending.hasPendingFor("u1")).thenReturn(true);

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verifyNoInteractions(snapshotter);
        verify(store, never()).put(any(), any());
    }

    @Test
    void suspendIfPending_snapshotTaken_storesIt() {
        SuspendedTask task = task(List.of());
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD)).thenReturn(Mono.just(task));

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(store).put("u1", task);
    }

    @Test
    void suspendIfPending_emptySnapshot_storesNothing() {
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD)).thenReturn(Mono.empty());

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(store, never()).put(any(), any());
    }

    @Test
    void suspendIfPending_failingSnapshot_completesEmpty() {
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD))
                .thenReturn(Mono.error(new IllegalStateException("boom")));

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(store, never()).put(any(), any());
    }

    @Test
    void suspendIfPending_failingStore_completesEmpty() {
        SuspendedTask task = task(List.of());
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD)).thenReturn(Mono.just(task));
        doThrow(new IllegalStateException("boom")).when(store).put("u1", task);

        assertThatCode(() -> service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block())
                .doesNotThrowAnyException();
    }

    @Test
    void suspendIfPending_throwingPendingCheck_completesEmpty() {
        when(pending.hasPendingFor("u1")).thenThrow(new IllegalStateException("boom"));

        assertThatCode(() -> service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block())
                .doesNotThrowAnyException();
        verifyNoInteractions(snapshotter);
        verify(store, never()).put(any(), any());
    }

    @Test
    void notice_noTask_isEmpty() {
        when(store.find("u1")).thenReturn(Optional.empty());

        assertThat(service.notice("u1").collectList().block()).isEmpty();
        verifyNoInteractions(notice);
    }

    @Test
    void notice_storedTask_emitsItsEvent() {
        SuspendedTask task = task(List.of());
        when(store.find("u1")).thenReturn(Optional.of(task));
        when(notice.toEvent(task)).thenReturn("{\"event\":\"suspended_task\"}");

        assertThat(service.notice("u1").collectList().block()).containsExactly("{\"event\":\"suspended_task\"}");
    }

    @Test
    void takeAndDiscard_anyUser_delegateToTheStore() {
        SuspendedTask task = task(List.of());
        when(store.take("u1")).thenReturn(Optional.of(task));

        assertThat(service.take("u1")).contains(task);
        assertThat(service.discard("u1")).contains(task);

        verify(store, times(2)).take("u1");
    }

    @Test
    void notice_confirmCardOpen_staysSilent() {
        when(pending.hasPendingFor("u1")).thenReturn(true);
        when(store.find("u1")).thenReturn(Optional.of(task(List.of())));

        assertThat(service.notice("u1").collectList().block()).isEmpty();
        verifyNoInteractions(notice);
    }

    @Test
    void notice_confirmCardResolved_comesBackWithTheStoredTask() {
        SuspendedTask task = task(List.of());
        when(pending.hasPendingFor("u1")).thenReturn(true, false);
        when(store.find("u1")).thenReturn(Optional.of(task));
        when(notice.toEvent(task)).thenReturn("{\"event\":\"suspended_task\"}");

        assertThat(service.notice("u1").collectList().block()).isEmpty();
        assertThat(service.notice("u1").collectList().block()).containsExactly("{\"event\":\"suspended_task\"}");
    }
}
