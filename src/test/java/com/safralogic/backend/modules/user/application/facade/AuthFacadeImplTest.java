package com.safralogic.backend.modules.user.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.auth.UserLogout;
import com.safralogic.backend.modules.user.application.service.auth.UserTokenRefresher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryGenerationService;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryValidationService;
import com.safralogic.backend.modules.user.application.service.user.UserPermanentPasswordService;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

@ExtendWith(MockitoExtension.class)
class AuthFacadeImplTest {

    @Mock private UserAuthenticator userAuthenticator;
    @Mock private UserTokenRefresher userTokenRefresher;
    @Mock private PasswordRecoveryGenerationService passwordRecoveryGenerationService;
    @Mock private PasswordRecoveryValidationService passwordRecoveryValidationService;
    @Mock private UserFindPort userFindPort;
    @Mock private UserPermanentPasswordService userPermanentPasswordService;
    @Mock private NotificationPort notificationPort;
    @Mock private UserLogout userLogout;

    @InjectMocks
    private AuthFacadeImpl authFacade;

    @Test
    void should_ReturnSuccess_when_AuthenticateSucceeds() {
        // Arrange
        AuthTokenResult tokens = new AuthTokenResult("access", "refresh", 3600L);
        when(userAuthenticator.authenticate("user", "pass", false)).thenReturn(tokens);

        // Act
        AuthLoginResult result = authFacade.login("user", "pass", false);

        // Assert
        assertThat(result).isInstanceOf(AuthLoginResult.Success.class);
        AuthLoginResult.Success success = (AuthLoginResult.Success) result;
        assertThat(success.accessToken()).isEqualTo("access");
        assertThat(success.refreshToken()).isEqualTo("refresh");
        assertThat(success.expiresIn()).isEqualTo(3600L);
    }

    @Test
    void should_ReturnPasswordChangeRequired_when_MandatoryPasswordChangeThrown() {
        // Arrange
        when(userAuthenticator.authenticate("user", "temp", false))
                .thenThrow(new UserBusinessException(
                        UserErrorCode.MANDATORY_PASSWORD_CHANGE,
                        "Senha temporária",
                        "user"));
        when(userFindPort.findIdByUsername("user")).thenReturn("keycloak-uuid-123");

        // Act
        AuthLoginResult result = authFacade.login("user", "temp", false);

        // Assert
        assertThat(result).isInstanceOf(AuthLoginResult.PasswordChangeRequired.class);
        AuthLoginResult.PasswordChangeRequired req = (AuthLoginResult.PasswordChangeRequired) result;
        assertThat(req.userId()).isEqualTo("keycloak-uuid-123");
    }

    @Test
    void should_RethrowException_when_AuthenticationFails() {
        // Arrange
        UserBusinessException authException = new UserBusinessException(
                UserErrorCode.AUTHENTICATION_FAILED, "Credenciais inválidas", "user");
        when(userAuthenticator.authenticate("user", "wrong", false)).thenThrow(authException);

        // Act & Assert
        assertThatThrownBy(() -> authFacade.login("user", "wrong", false))
                .isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> assertThat(((UserBusinessException) ex).getUserErrorCode())
                        .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
    }

    @Test
    void should_ForwardOfflineAccess_when_LoginRequestsIt() {
        AuthTokenResult tokens = new AuthTokenResult("access", "refresh", 300L);
        when(userAuthenticator.authenticate("user", "pass", true)).thenReturn(tokens);

        AuthLoginResult result = authFacade.login("user", "pass", true);

        assertThat(result).isInstanceOf(AuthLoginResult.Success.class);
        verify(userAuthenticator).authenticate("user", "pass", true);
    }
}
