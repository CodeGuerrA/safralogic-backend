package com.safralogic.backend.modules.user.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.application.exception.RemoteWipeRequestedException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.auth.UserLogout;
import com.safralogic.backend.modules.user.application.service.auth.UserTokenRefresher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryDispatcher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryValidationService;
import com.safralogic.backend.modules.user.application.service.user.RemoteWipeService;
import com.safralogic.backend.modules.user.application.service.user.UserPermanentPasswordService;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.shared.exception.BusinessException;

/** /auth/refresh-token e a limpeza remota: a decisão vem do token e do pedido, antes e depois do Keycloak. */
class AuthFacadeRemoteWipeRefreshTest {

    private final UserTokenRefresher refresher = mock(UserTokenRefresher.class);
    private final RemoteWipeService wipe = mock(RemoteWipeService.class);
    private AuthFacadeImpl facade;

    /** Recusa do Keycloak (grant inválido / sessão revogada): 401 de uma BusinessException. */
    private static final class KeycloakRefusal extends BusinessException {
        KeycloakRefusal() {
            super("keycloak.invalid.grant", "recusado", HttpStatus.UNAUTHORIZED);
        }
    }

    @BeforeEach
    void setUp() {
        facade = new AuthFacadeImpl(mock(UserAuthenticator.class), refresher, mock(PasswordRecoveryDispatcher.class),
                mock(PasswordRecoveryValidationService.class), mock(UserFindPort.class),
                mock(UserPermanentPasswordService.class), mock(UserLogout.class), wipe);
    }

    @Test
    void anOldTokenIsRefusedWithTheStableCode_andKeycloakIsNeverCalled() {
        when(wipe.blocksRefresh("velho")).thenReturn(true);

        assertThatThrownBy(() -> facade.refreshToken("velho"))
                .isInstanceOfSatisfying(RemoteWipeRequestedException.class, e -> {
                    assertThat(e.getPublicCode()).isEqualTo("REMOTE_WIPE_REQUESTED");
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                });
        verifyNoInteractions(refresher); // vale também com o Keycloak fora do ar
    }

    @Test
    void aNewTokenGoesThroughTheCurrentFlow() {
        AuthTokenResult tokens = new AuthTokenResult("a", "r", 300L);
        when(wipe.blocksRefresh("novo")).thenReturn(false);
        when(refresher.refresh("novo")).thenReturn(tokens);

        assertThat(facade.refreshToken("novo")).isSameAs(tokens);
    }

    @Test
    void keycloakDownDoesNotOpenAnOldRefresh_andDoesNotHideTheOutageForANewOne() {
        when(wipe.blocksRefresh("velho")).thenReturn(true);
        BusinessException outage = new BusinessException("keycloak.connectivity.error", "fora",
                HttpStatus.SERVICE_UNAVAILABLE) {
        };
        when(refresher.refresh("novo")).thenThrow(outage);
        when(wipe.blocksRefresh("novo")).thenReturn(false);

        assertThatThrownBy(() -> facade.refreshToken("velho")).isInstanceOf(RemoteWipeRequestedException.class);
        assertThatThrownBy(() -> facade.refreshToken("novo")).isSameAs(outage);
    }

    @Test
    void whenKeycloakRefusesAndAWipeWasRequestedAfterThePreCheck_theCodeStillComesOut() {
        when(wipe.blocksRefresh("t")).thenReturn(false, true); // o pedido chegou durante a chamada
        when(refresher.refresh("t")).thenThrow(new KeycloakRefusal());

        assertThatThrownBy(() -> facade.refreshToken("t")).isInstanceOf(RemoteWipeRequestedException.class);
    }

    @Test
    void aPlainKeycloakRefusalStaysTheCurrent401() {
        KeycloakRefusal refusal = new KeycloakRefusal();
        when(wipe.blocksRefresh(anyString())).thenReturn(false);
        when(refresher.refresh("t")).thenThrow(refusal);

        assertThatThrownBy(() -> facade.refreshToken("t")).isSameAs(refusal);
        verify(wipe, org.mockito.Mockito.times(2)).blocksRefresh("t");
    }
}
