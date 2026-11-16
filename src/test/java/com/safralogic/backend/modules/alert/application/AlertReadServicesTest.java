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
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.alert.application.exception.AlertNotFoundException;
import com.safralogic.backend.modules.alert.application.service.MarkAlertReadService;
import com.safralogic.backend.modules.alert.application.service.MarkAllAlertsReadService;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.port.AlertFindPort;
import com.safralogic.backend.modules.alert.domain.port.AlertUpdatePort;

class AlertReadServicesTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private final Clock clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 9, 0).atZone(ZONE).toInstant(), ZONE);
    private final AlertFindPort find = mock(AlertFindPort.class);
    private final AlertUpdatePort update = mock(AlertUpdatePort.class);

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
        when(update.markAllRead("ana", LocalDateTime.of(2026, 11, 16, 9, 0))).thenReturn(3);

        assertThat(new MarkAllAlertsReadService(update, clock).execute("ana")).isEqualTo(3);
    }
}
