package com.safralogic.backend.modules.user.application.service.emailchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.orchestrator.UpdateUserOrchestrator;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeConfirmationResult;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress.Outcome;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeSide;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.notification.EmailChangeNotificationPort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;

/** OWASP, conta sem MFA: a troca só acontece quando os DOIS endereços confirmam, em qualquer ordem. */
class EmailChangeConfirmationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-16T12:00:00Z");
    private static final String TOKEN = "token-do-link";
    private static final String HASH = EmailChangeToken.hash(TOKEN);

    private final EmailChangePort port = mock(EmailChangePort.class);
    private final UpdateUserOrchestrator orchestrator = mock(UpdateUserOrchestrator.class);
    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private final UserFinderService finder = mock(UserFinderService.class);
    private final EmailChangeNotificationPort notifications = mock(EmailChangeNotificationPort.class);
    private final EmailChangeConfirmationService service = new EmailChangeConfirmationService(
            port, orchestrator, identity, finder, notifications, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void knownUser() {
        when(finder.findById("u1")).thenReturn(
                User.builder().keycloakId("kc-1").username("Maria").email("velho@fazenda.com").build());
    }

    private PendingEmailChange pending(Instant expiresAt, boolean newDone, boolean currentDone) {
        return new PendingEmailChange("u1", "novo@fazenda.com", "hn", "hc", "hx", expiresAt, newDone, currentDone);
    }

    private EmailChangeProgress progress(Outcome outcome, EmailChangeSide side, PendingEmailChange pending) {
        return new EmailChangeProgress(outcome, side, pending);
    }

    private void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(UserBusinessException.class, e -> {
            assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID);
            assertThat(e.getHttpStatus().value()).isEqualTo(400);
            assertThat(e.getPublicCode()).isEqualTo("EMAIL_CHANGE_TOKEN_INVALID");
        });
    }

    @Test
    void firstLink_onlyMarksThatAddress_andTheEmailDoesNotChange() {
        when(port.confirm(HASH)).thenReturn(progress(Outcome.WAITING_OTHER, EmailChangeSide.NEW,
                pending(NOW.plusSeconds(600), true, false)));

        EmailChangeConfirmationResult result = service.confirm(TOKEN);

        assertThat(result.completed()).isFalse();
        // O link é procurado pelo hash, nunca pelo texto
        verify(port).confirm(HASH);
        verifyNoInteractions(orchestrator, identity);
    }

    @Test
    void secondLink_inEitherOrder_changesTheEmail_andEndsEverySession() {
        for (EmailChangeSide side : EmailChangeSide.values()) {
            when(port.confirm(HASH)).thenReturn(progress(Outcome.COMPLETED, side, pending(NOW.plusSeconds(600), true, true)));
            when(orchestrator.execute("u1", "novo@fazenda.com"))
                    .thenReturn(User.builder().keycloakId("kc-1").email("novo@fazenda.com").build());
            when(identity.endAllSessions("kc-1")).thenReturn(true);

            EmailChangeConfirmationResult result = service.confirm(TOKEN);

            assertThat(result.completed()).isTrue();
            assertThat(result.sessionsEnded()).isTrue();
        }
        InOrder order = inOrder(port, orchestrator, identity);
        order.verify(port).confirm(HASH);
        order.verify(orchestrator).execute("u1", "novo@fazenda.com");
        order.verify(identity).endAllSessions("kc-1");
    }

    @Test
    void expiredOrUnknownOrReusedOrCancelledLink_getsTheSameRefusal_andNothingChanges() {
        when(port.confirm(HASH))
                .thenReturn(progress(Outcome.COMPLETED, EmailChangeSide.NEW, pending(NOW.minusSeconds(1), true, true)))
                .thenReturn(progress(Outcome.WAITING_OTHER, EmailChangeSide.NEW, pending(NOW.minusSeconds(1), true, false)))
                .thenReturn(EmailChangeProgress.invalid());

        for (int i = 0; i < 3; i++) {
            assertInvalid(() -> service.confirm(TOKEN));
        }
        verifyNoInteractions(orchestrator, identity);
        verify(port, never()).restore(any(), any());
    }

    /* B1: o cancelamento que chega primeiro retira a troca; a confirmação que chega depois só recebe INVALID. */
    @Test
    void cancelWinsTheRace_theLaterConfirmationIsRefused_andTheEmailNeverChanges() {
        when(port.cancel(EmailChangeToken.hash("cancelar")))
                .thenReturn(java.util.Optional.of(pending(NOW.plusSeconds(600), true, false)));
        when(port.confirm(HASH)).thenReturn(EmailChangeProgress.invalid());

        assertThat(port.cancel(EmailChangeToken.hash("cancelar"))).isPresent();
        assertInvalid(() -> service.confirm(TOKEN));

        verifyNoInteractions(orchestrator, identity);
    }

    /* B3: falha técnica depois de gastar o link: a troca volta com o prazo que restava e o link usado de novo valendo. */
    @Test
    void technicalFailure_putsTheChangeBackWithTheRemainingTimeAndTheUsedLinkUnused() {
        PendingEmailChange both = pending(NOW.plusSeconds(600), true, true);
        when(port.confirm(HASH)).thenReturn(progress(Outcome.COMPLETED, EmailChangeSide.CURRENT, both));
        RuntimeException keycloakDown = new IllegalStateException("keycloak fora");
        when(orchestrator.execute("u1", "novo@fazenda.com")).thenThrow(keycloakDown);

        assertThatThrownBy(() -> service.confirm(TOKEN)).isSameAs(keycloakDown);

        ArgumentCaptor<PendingEmailChange> restored = ArgumentCaptor.forClass(PendingEmailChange.class);
        verify(port).restore(restored.capture(), org.mockito.ArgumentMatchers.eq(Duration.ofSeconds(600)));
        assertThat(restored.getValue().currentConfirmed()).isFalse();
        assertThat(restored.getValue().newConfirmed()).isTrue();
        verifyNoInteractions(identity);
    }

    @Test
    void addressTakenByAnotherAccount_409_isNotPutBack() {
        when(port.confirm(HASH)).thenReturn(progress(Outcome.COMPLETED, EmailChangeSide.NEW,
                pending(NOW.plusSeconds(600), true, true)));
        UserBusinessException taken = new UserBusinessException(UserErrorCode.EMAIL_ALREADY_EXISTS, "em uso", "x");
        when(orchestrator.execute("u1", "novo@fazenda.com")).thenThrow(taken);

        assertThatThrownBy(() -> service.confirm(TOKEN)).isSameAs(taken);

        verify(port, never()).restore(any(), any());
    }

    /* B4: a troca valeu, mas o encerramento das sessões falhou: a resposta avisa, em vez de sucesso puro. */
    @Test
    void sessionsThatCouldNotBeEnded_areReported_notHidden() {
        when(port.confirm(HASH)).thenReturn(progress(Outcome.COMPLETED, EmailChangeSide.NEW,
                pending(NOW.plusSeconds(600), true, true)));
        when(orchestrator.execute("u1", "novo@fazenda.com"))
                .thenReturn(User.builder().keycloakId("kc-1").email("novo@fazenda.com").build());

        when(identity.endAllSessions("kc-1")).thenReturn(false);
        assertThat(service.confirm(TOKEN)).isEqualTo(EmailChangeConfirmationResult.completed(false));

        doThrow(new IllegalStateException("keycloak")).when(identity).endAllSessions("kc-1");
        assertThat(service.confirm(TOKEN)).isEqualTo(EmailChangeConfirmationResult.completed(false));
        verify(orchestrator, times(2)).execute("u1", "novo@fazenda.com");
    }

    /* B2: o endereço antigo recebe o aviso de troca concluída, com o contato do suporte no corpo do e-mail. */
    @Test
    void completion_warnsTheOldAddress_andAFailureToWarnNeverUndoesTheChange() {
        when(port.confirm(HASH)).thenReturn(progress(Outcome.COMPLETED, EmailChangeSide.NEW,
                pending(NOW.plusSeconds(600), true, true)));
        when(orchestrator.execute("u1", "novo@fazenda.com"))
                .thenReturn(User.builder().keycloakId("kc-1").email("novo@fazenda.com").build());
        when(identity.endAllSessions("kc-1")).thenReturn(true);

        service.confirm(TOKEN);
        verify(notifications).sendEmailChangeCompleted("Maria", "velho@fazenda.com", "novo@fazenda.com");

        doThrow(new IllegalStateException("fila cheia")).when(notifications)
                .sendEmailChangeCompleted("Maria", "velho@fazenda.com", "novo@fazenda.com");
        assertThat(service.confirm(TOKEN).completed()).isTrue();
    }

    @Test
    void waitingLink_doesNotWarnAnyone() {
        when(port.confirm(HASH)).thenReturn(progress(Outcome.WAITING_OTHER, EmailChangeSide.NEW,
                pending(NOW.plusSeconds(600), true, false)));
        service.confirm(TOKEN);
        verifyNoInteractions(notifications);
    }
}
