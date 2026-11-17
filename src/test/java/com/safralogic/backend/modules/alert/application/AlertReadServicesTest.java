package com.safralogic.backend.modules.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.data.domain.PageRequest;
import com.safralogic.backend.modules.alert.application.service.CountUnreadAlertsService;
import com.safralogic.backend.modules.alert.application.service.GenerateAlertsService;
import com.safralogic.backend.modules.alert.application.service.ListAlertsService;
import com.safralogic.backend.modules.alert.application.service.ReconcileAlertsService;
import com.safralogic.backend.modules.alert.domain.port.AlertListPort;
import com.safralogic.backend.shared.pagination.PageResult;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.alert.application.exception.AlertNotFoundException;
import com.safralogic.backend.modules.alert.application.service.MarkAlertReadService;
import com.safralogic.backend.modules.alert.application.service.MarkAllAlertsReadService;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.port.AlertFindPort;
import com.safralogic.backend.modules.alert.domain.port.AlertReadMarker;
import com.safralogic.backend.modules.alert.domain.port.AllAlertsReadMarker;

class AlertReadServicesTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private final Clock clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 9, 0).atZone(ZONE).toInstant(), ZONE);
    private final AlertFindPort find = mock(AlertFindPort.class);
    private final AlertReadMarker update = mock(AlertReadMarker.class);
    private final AllAlertsReadMarker updateAll = mock(AllAlertsReadMarker.class);

    @Test
    void markRead_ownAlert_updatesOnlyReadAt() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 16, 9, 0);
        Alert unread = Alert.builder().id(1L).userId("ana").build();
        Alert read = unread.toBuilder().readAt(now).build();
        when(find.findByIdAndUserId(1L, "ana")).thenReturn(Optional.of(unread), Optional.of(read));
        when(update.markRead(1L, "ana", now)).thenReturn(1);

        Alert result = new MarkAlertReadService(find, update, clock).execute(1L, "ana");

        // UPDATE só da coluna read_at (sem regravar a linha inteira) e a leitura do estado final
        verify(update).markRead(1L, "ana", now);
        assertThat(result.isUnread()).isFalse();
        assertThat(result.getReadAt()).isEqualTo(now);
    }

    @Test
    void markRead_alertOfAnotherUser_is404_andNothingIsWritten() {
        when(find.findByIdAndUserId(1L, "bruno")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new MarkAlertReadService(find, update, clock).execute(1L, "bruno"))
                .isInstanceOfSatisfying(AlertNotFoundException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(update, never()).markRead(any(), any(), any());
    }

    @Test
    void markRead_alreadyRead_doesNotWriteAgain() {
        Alert alert = Alert.builder().id(1L).userId("ana").readAt(LocalDateTime.of(2026, 11, 15, 7, 0)).build();
        when(find.findByIdAndUserId(1L, "ana")).thenReturn(Optional.of(alert));

        Alert result = new MarkAlertReadService(find, update, clock).execute(1L, "ana");

        assertThat(result.getReadAt()).isEqualTo(LocalDateTime.of(2026, 11, 15, 7, 0));
        verify(update, never()).markRead(any(), any(), any());
    }

    @Test
    void markAllRead_returnsHowManyChanged_forTheTokenUserOnly() {
        when(updateAll.markAllRead("ana", LocalDateTime.of(2026, 11, 16, 9, 0))).thenReturn(3);

        assertThat(new MarkAllAlertsReadService(updateAll, clock).execute("ana")).isEqualTo(3);
    }

    // ---- contagem e lista conferem na hora, antes de responder ----

    private final AlertListPort list = mock(AlertListPort.class);
    private final GenerateAlertsService generate = mock(GenerateAlertsService.class);
    private final ReconcileAlertsService reconcile = mock(ReconcileAlertsService.class);

    @Test
    void count_generatesAndResolvesForTheTokenUser_beforeCounting() {
        when(list.countUnread("ana")).thenReturn(4L);

        long count = new CountUnreadAlertsService(list, generate, reconcile).execute("ana");

        InOrder order = Mockito.inOrder(generate, reconcile, list);
        order.verify(generate).generateForUser("ana");
        order.verify(reconcile).reconcileOnRead("ana");
        order.verify(list).countUnread("ana");
        assertThat(count).isEqualTo(4L);
    }

    @Test
    void count_generationFails_stillReturnsTheCount_andStillResolves() {
        when(generate.generateForUser("ana")).thenThrow(new IllegalStateException("banco de operações fora"));
        when(list.countUnread("ana")).thenReturn(2L);

        assertThat(new CountUnreadAlertsService(list, generate, reconcile).execute("ana")).isEqualTo(2L);
        verify(reconcile).reconcileOnRead("ana");
    }

    @Test
    void count_reconcileFails_stillReturnsTheCount() {
        when(reconcile.reconcileOnRead("ana")).thenThrow(new IllegalStateException("fora"));
        when(list.countUnread("ana")).thenReturn(2L);

        assertThat(new CountUnreadAlertsService(list, generate, reconcile).execute("ana")).isEqualTo(2L);
    }

    @Test
    void list_generatesAndResolvesForTheTokenUser_beforeListing() {
        var pageable = PageRequest.of(0, 20);
        when(list.listByUser(any(), org.mockito.ArgumentMatchers.anyBoolean(), any()))
                .thenReturn(new PageResult<>(List.of(), 0));

        new ListAlertsService(list, generate, reconcile).execute("ana", false, pageable);

        InOrder order = Mockito.inOrder(generate, reconcile, list);
        order.verify(generate).generateForUser("ana");
        order.verify(reconcile).reconcileOnRead("ana");
        order.verify(list).listByUser(any(), any(Boolean.class), any());
    }

    @Test
    void list_generationFails_stillLists() {
        when(generate.generateForUser("ana")).thenThrow(new IllegalStateException("fora"));
        when(list.listByUser(any(), org.mockito.ArgumentMatchers.anyBoolean(), any()))
                .thenReturn(new PageResult<>(List.of(), 0));

        assertThat(new ListAlertsService(list, generate, reconcile).execute("ana", false, PageRequest.of(0, 20)).getTotalElements())
                .isZero();
    }
}
