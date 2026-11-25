package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
import com.safralogic.backend.modules.ai.domain.port.PendingActionPort;

import reactor.core.publisher.Mono;

class SuspendedTaskServiceTest {

    private final TaskSnapshotter snapshotter = mock(TaskSnapshotter.class);
    private final SuspendedTaskStore store = mock(SuspendedTaskStore.class);
    private final PendingActionPort pending = mock(PendingActionPort.class);
    private final SuspendedTaskNotice notice = mock(SuspendedTaskNotice.class);
    private final SuspendedTaskService service = new SuspendedTaskService(snapshotter, store, pending, notice);

    private static SuspendedTask task(List<CollectedItem> collected) {
        return new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD, "Cadastro do talhão", collected,
                List.of("Área", "Cultura"));
    }

    @Test
    void skipsNonCollectionFlow() {
        service.suspendIfPending("u1", FlowState.SEASON_ACTIVE, RouteDecision.SEASON_RESULT).block();

        verifyNoInteractions(snapshotter);
        verify(store, never()).put(any(), any());
    }

    @Test
    void skipsWhenCardOpen() {
        when(pending.hasPendingFor("u1")).thenReturn(true);

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verifyNoInteractions(snapshotter);
        verify(store, never()).put(any(), any());
    }

    @Test
    void storesSnapshot() {
        SuspendedTask task = task(List.of());
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD)).thenReturn(Mono.just(task));

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(store).put("u1", task);
    }

    @Test
    void emptySnapshotStoresNothing() {
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD)).thenReturn(Mono.empty());

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(store, never()).put(any(), any());
    }

    @Test
    void failingSnapshotCompletesEmpty() {
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD))
                .thenReturn(Mono.error(new IllegalStateException("boom")));

        service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(store, never()).put(any(), any());
    }

    @Test
    void failingStoreCompletesEmpty() {
        SuspendedTask task = task(List.of());
        when(snapshotter.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD)).thenReturn(Mono.just(task));
        doThrow(new IllegalStateException("boom")).when(store).put("u1", task);

        assertThatCode(() -> service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block())
                .doesNotThrowAnyException();
    }

    @Test
    void throwingPendingCheckCompletesEmpty() {
        when(pending.hasPendingFor("u1")).thenThrow(new IllegalStateException("boom"));

        assertThatCode(() -> service.suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block())
                .doesNotThrowAnyException();
        verifyNoInteractions(snapshotter);
        verify(store, never()).put(any(), any());
    }

    @Test
    void noticeEmptyWithoutTask() {
        when(store.find("u1")).thenReturn(Optional.empty());

        assertThat(service.notice("u1").collectList().block()).isEmpty();
        verifyNoInteractions(notice);
    }

    @Test
    void noticeEmitsEventOfStoredTask() {
        SuspendedTask task = task(List.of());
        when(store.find("u1")).thenReturn(Optional.of(task));
        when(notice.toEvent(task)).thenReturn("{\"event\":\"suspended_task\"}");

        assertThat(service.notice("u1").collectList().block()).containsExactly("{\"event\":\"suspended_task\"}");
    }

    @Test
    void takeAndDiscardDelegateToStore() {
        SuspendedTask task = task(List.of());
        when(store.take("u1")).thenReturn(Optional.of(task));

        assertThat(service.take("u1")).contains(task);
        service.discard("u1");

        verify(store).discard("u1");
    }

    @Test
    void noticeStaysSilentWhileAConfirmCardIsOpen() {
        when(pending.hasPendingFor("u1")).thenReturn(true);
        when(store.find("u1")).thenReturn(Optional.of(task(List.of())));

        assertThat(service.notice("u1").collectList().block()).isEmpty();
        verifyNoInteractions(notice);
    }

    @Test
    void noticeComesBackOnceTheConfirmCardIsResolved() {
        SuspendedTask task = task(List.of());
        when(pending.hasPendingFor("u1")).thenReturn(true, false);
        when(store.find("u1")).thenReturn(Optional.of(task));
        when(notice.toEvent(task)).thenReturn("{\"event\":\"suspended_task\"}");

        assertThat(service.notice("u1").collectList().block()).isEmpty();
        assertThat(service.notice("u1").collectList().block()).containsExactly("{\"event\":\"suspended_task\"}");
    }

    @Test
    void resumeMessageExact() {
        SuspendedTask task = task(List.of(new CollectedItem("Fazenda", "Esperança"),
                new CollectedItem("Nome", "Boa Vista")));

        assertThat(SuspendedTaskService.resumeMessage(task)).isEqualTo(
                "Retomando a tarefa: Cadastro do talhão. Já informado: Fazenda: Esperança; Nome: Boa Vista. "
                        + "Falta: Área, Cultura. Peça só o que falta.");
    }

    @Test
    void resumeMessageWithoutCollected() {
        assertThat(SuspendedTaskService.resumeMessage(task(List.of()))).isEqualTo(
                "Retomando a tarefa: Cadastro do talhão. Falta: Área, Cultura. Peça só o que falta.");
    }
}
