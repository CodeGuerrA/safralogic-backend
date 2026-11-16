package com.safralogic.backend.modules.user.application.service.emailchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.application.validator.EmailUpdateValidator;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.port.notification.EmailChangeNotificationPort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;
import com.safralogic.backend.modules.user.fixture.UserFixture;

/**
 * OWASP, troca de e-mail: reautentica com a senha atual, guarda o endereço novo como pendente (hash, nunca o
 * token), manda os links aos DOIS endereços e não troca nada antes da confirmação. Nenhum e-mail real sai: o canal é mock.
 */
class EmailChangeRequestServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-16T12:00:00Z");

    private final UserFinderService finder = mock(UserFinderService.class);
    private final UserAuthenticator authenticator = mock(UserAuthenticator.class);
    private final EmailUpdateValidator validator = mock(EmailUpdateValidator.class);
    private final EmailChangePort port = mock(EmailChangePort.class);
    private final EmailChangeNotificationPort notifications = mock(EmailChangeNotificationPort.class);
    private final EmailChangeRequestService service = new EmailChangeRequestService(
            finder, authenticator, validator, port, notifications, Clock.fixed(NOW, ZoneOffset.UTC));

    private final User user = UserFixture.validUser();

    @Test
    void wrongPassword_isRefusedWithItsOwnCode_andNothingIsStoredOrSent() {
        when(finder.findById("u1")).thenReturn(user);
        doThrow(new UserBusinessException(UserErrorCode.AUTHENTICATION_FAILED, "x", user.getEmail()))
                .when(authenticator).authenticate(user.getEmail(), "errada");

        assertThatThrownBy(() -> service.request("u1", "novo@fazenda.com", "errada"))
                .isInstanceOfSatisfying(UserBusinessException.class, e -> {
                    assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_CHANGE_WRONG_PASSWORD);
                    assertThat(e.getHttpStatus().value()).isEqualTo(400);
                    assertThat(e.getPublicCode()).isEqualTo("EMAIL_CHANGE_WRONG_PASSWORD");
                });

        verifyNoInteractions(validator, port, notifications);
    }

    @Test
    void identityProviderFailure_isNotReportedAsWrongPassword() {
        when(finder.findById("u1")).thenReturn(user);
        UserBusinessException keycloakDown = new UserBusinessException(UserErrorCode.USER_READ_FAILED, "fora", null);
        doThrow(keycloakDown).when(authenticator).authenticate(anyString(), anyString());

        assertThatThrownBy(() -> service.request("u1", "novo@fazenda.com", "qualquer")).isSameAs(keycloakDown);
        verifyNoInteractions(port, notifications);
    }

    @Test
    void success_storesOnlyHashes_andSendsTheThreeLinksToTheTwoAddresses() {
        when(finder.findById("u1")).thenReturn(user);

        PendingEmailChange result = service.request("u1", "  Novo@Fazenda.COM ", "SenhaCerta@1");

        verify(authenticator).authenticate(user.getEmail(), "SenhaCerta@1");
        verify(validator).validate(user, "novo@fazenda.com");

        ArgumentCaptor<PendingEmailChange> stored = ArgumentCaptor.forClass(PendingEmailChange.class);
        verify(port).save(stored.capture(), eq(Duration.ofHours(1)));
        ArgumentCaptor<String> newToken = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> currentToken = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> cancelToken = ArgumentCaptor.forClass(String.class);
        verify(notifications).sendEmailChangeConfirmation(eq(user), eq("novo@fazenda.com"), newToken.capture(),
                eq(Duration.ofHours(1)));
        verify(notifications).sendEmailChangeCurrentAddressConfirmation(eq(user), eq("novo@fazenda.com"),
                currentToken.capture(), cancelToken.capture(), eq(Duration.ofHours(1)));

        assertThat(stored.getValue()).isEqualTo(result);
        assertThat(result.newEmail()).isEqualTo("novo@fazenda.com");
        assertThat(result.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(1)));
        assertThat(result.newConfirmed()).isFalse();
        assertThat(result.currentConfirmed()).isFalse();
        // O que fica guardado é o hash; o token em texto só vai por e-mail
        assertThat(result.newConfirmHash()).isEqualTo(EmailChangeToken.hash(newToken.getValue()))
                .isNotEqualTo(newToken.getValue());
        assertThat(result.currentConfirmHash()).isEqualTo(EmailChangeToken.hash(currentToken.getValue()));
        assertThat(result.cancelHash()).isEqualTo(EmailChangeToken.hash(cancelToken.getValue()))
                .isNotEqualTo(cancelToken.getValue());
        // Os três links são diferentes: quem tem um não usa o outro
        assertThat(java.util.Set.of(newToken.getValue(), currentToken.getValue(), cancelToken.getValue())).hasSize(3);
        assertThat(newToken.getValue()).hasSizeGreaterThanOrEqualTo(43);
    }

    @Test
    void invalidNewEmail_isStoppedBeforeAnythingIsStoredOrSent() {
        when(finder.findById("u1")).thenReturn(user);
        UserBusinessException taken = new UserBusinessException(UserErrorCode.EMAIL_ALREADY_EXISTS, "em uso", "x");
        doThrow(taken).when(validator).validate(any(), anyString());

        assertThatThrownBy(() -> service.request("u1", "novo@fazenda.com", "SenhaCerta@1")).isSameAs(taken);

        verify(port, never()).save(any(), any());
        verifyNoInteractions(notifications);
    }

    @Test
    void findPending_hidesAnExpiredChange() {
        when(port.findByUser("u1")).thenReturn(java.util.Optional.of(PendingEmailChange.requested("u1", "n@x.com", "a", "b", "c",
                NOW.minusSeconds(1))));
        assertThat(service.findPending("u1")).isEmpty();

        when(port.findByUser("u1")).thenReturn(java.util.Optional.of(PendingEmailChange.requested("u1", "n@x.com", "a", "b", "c",
                NOW.plusSeconds(60))));
        assertThat(service.findPending("u1")).isPresent();
    }
}
