package com.safralogic.backend.modules.user.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.RemoteWipePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

class RemoteWipeServiceTest {

    private final UserExistencePort users = mock(UserExistencePort.class);
    private final RemoteWipePort wipes = mock(RemoteWipePort.class);
    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private RemoteWipeService service;

    @BeforeEach
    void setUp() {
        service = new RemoteWipeService(users, wipes, identity);
    }

    @Test
    void recordsTheRequestBeforeRevokingTheSessions() {
        when(users.existsByKeycloakId("kc-1")).thenReturn(true);
        when(identity.endAllSessions("kc-1")).thenReturn(true);

        Instant requestedAt = service.request("kc-1");

        InOrder order = inOrder(wipes, identity);
        order.verify(wipes).request("kc-1", requestedAt);
        order.verify(identity).endAllSessions("kc-1");
    }

    @Test
    void aFailureToRevokeTheSessionsDoesNotLoseTheRequest() {
        when(users.existsByKeycloakId("kc-1")).thenReturn(true);
        when(identity.endAllSessions("kc-1")).thenReturn(false);

        Instant requestedAt = service.request("kc-1");

        assertThat(requestedAt).isNotNull();
        verify(wipes).request("kc-1", requestedAt);
    }

    @Test
    void anUnknownUserRecordsNothingAndRevokesNothing() {
        when(users.existsByKeycloakId("kc-x")).thenReturn(false);

        assertThatThrownBy(() -> service.request("kc-x")).isInstanceOf(UserNotFoundException.class);

        verify(wipes, never()).request(any(), any());
        verify(identity, never()).endAllSessions(any());
    }

    @Test
    void statusIsTrueOnlyForARequestNewerThanTheGivenInstant() {
        Instant requested = Instant.parse("2026-11-05T12:00:00Z");
        when(wipes.latestRequest("kc-1")).thenReturn(Optional.of(requested));

        assertThat(service.status("kc-1", requested.minusSeconds(1)).wipeRequested()).isTrue();
        assertThat(service.status("kc-1", requested).wipeRequested()).isFalse();
        assertThat(service.status("kc-1", requested.plusSeconds(1)).wipeRequested()).isFalse();
        assertThat(service.status("kc-1", null).wipeRequested()).isTrue();
    }

    @Test
    void statusIsFalseWhenTheUserNeverRequested() {
        when(wipes.latestRequest("kc-1")).thenReturn(Optional.empty());

        RemoteWipeService.Status status = service.status("kc-1", null);

        assertThat(status.wipeRequested()).isFalse();
        assertThat(status.requestedAt()).isNull();
    }
}
