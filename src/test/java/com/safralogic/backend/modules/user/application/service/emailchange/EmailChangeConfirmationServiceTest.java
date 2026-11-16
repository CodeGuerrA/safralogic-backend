package com.safralogic.backend.modules.user.application.service.emailchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.orchestrator.UpdateUserOrchestrator;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;

class EmailChangeConfirmationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-16T12:00:00Z");
    private static final String TOKEN = "token-do-link";

    private final EmailChangePort port = mock(EmailChangePort.class);
    private final UpdateUserOrchestrator orchestrator = mock(UpdateUserOrchestrator.class);
    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private final EmailChangeConfirmationService service = new EmailChangeConfirmationService(
            port, orchestrator, identity, Clock.fixed(NOW, ZoneOffset.UTC));

    private PendingEmailChange pendingExpiringAt(Instant expiresAt) {
        return new PendingEmailChange("u1", "novo@fazenda.com", EmailChangeToken.hash(TOKEN), "cancel", expiresAt);
    }

    @Test
    void validLink_changesTheEmail_andEndsEverySession() {
        when(port.consumeByConfirmHash(EmailChangeToken.hash(TOKEN)))
                .thenReturn(Optional.of(pendingExpiringAt(NOW.plusSeconds(600))));
        User updated = User.builder().keycloakId("kc-1").email("novo@fazenda.com").build();
        when(orchestrator.execute("u1", "novo@fazenda.com")).thenReturn(updated);

        assertThat(service.confirm(TOKEN).getEmail()).isEqualTo("novo@fazenda.com");

        InOrder order = inOrder(port, orchestrator, identity);
        // O link é procurado pelo hash, nunca pelo texto
        order.verify(port).consumeByConfirmHash(EmailChangeToken.hash(TOKEN));
        order.verify(orchestrator).execute("u1", "novo@fazenda.com");
        order.verify(identity).endAllSessions("kc-1");
    }

    @Test
    void expiredLink_isRefused_andNothingChanges() {
        when(port.consumeByConfirmHash(EmailChangeToken.hash(TOKEN)))
                .thenReturn(Optional.of(pendingExpiringAt(NOW.minusSeconds(1))));

        assertThatThrownBy(() -> service.confirm(TOKEN))
                .isInstanceOfSatisfying(UserBusinessException.class, e -> {
                    assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID);
                    assertThat(e.getHttpStatus().value()).isEqualTo(400);
                    assertThat(e.getPublicCode()).isEqualTo("EMAIL_CHANGE_TOKEN_INVALID");
                });

        verifyNoInteractions(orchestrator, identity);
    }

    @Test
    void reusedLink_isRefused_withTheSameAnswerAsAnUnknownOne() {
        // O adapter devolve vazio para link já gasto e para link que nunca existiu
        when(port.consumeByConfirmHash(EmailChangeToken.hash(TOKEN)))
                .thenReturn(Optional.of(pendingExpiringAt(NOW.plusSeconds(600))))
                .thenReturn(Optional.empty());
        when(orchestrator.execute("u1", "novo@fazenda.com"))
                .thenReturn(User.builder().keycloakId("kc-1").email("novo@fazenda.com").build());

        service.confirm(TOKEN);

        assertThatThrownBy(() -> service.confirm(TOKEN))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID));
        verify(orchestrator, org.mockito.Mockito.times(1)).execute("u1", "novo@fazenda.com");
    }
}
