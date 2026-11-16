package com.safralogic.backend.modules.user.application.service.emailchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;

class EmailChangeCancellationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-16T12:00:00Z");

    private final EmailChangePort port = mock(EmailChangePort.class);
    private final EmailChangeCancellationService service = new EmailChangeCancellationService(
            port, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void validCancelLink_consumesIt() {
        when(port.consumeByCancelHash(EmailChangeToken.hash("t")))
                .thenReturn(Optional.of(new PendingEmailChange("u1", "n@x.com", "a", "b", NOW.plusSeconds(60))));

        service.cancelByToken("t");

        verify(port).consumeByCancelHash(EmailChangeToken.hash("t"));
    }

    @Test
    void unknownOrExpiredCancelLink_isRefused() {
        when(port.consumeByCancelHash(EmailChangeToken.hash("t")))
                .thenReturn(Optional.of(new PendingEmailChange("u1", "n@x.com", "a", "b", NOW.minusSeconds(1))))
                .thenReturn(Optional.empty());

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> service.cancelByToken("t"))
                    .isInstanceOfSatisfying(UserBusinessException.class,
                            e -> assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID));
        }
    }

    @Test
    void ownCancel_discardsThePendingChange() {
        service.cancelOwn("u1");
        verify(port).discard("u1");
    }
}
