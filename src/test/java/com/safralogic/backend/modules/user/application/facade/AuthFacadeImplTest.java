package com.safralogic.backend.modules.user.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.auth.UserLogout;
import com.safralogic.backend.modules.user.application.service.auth.UserTokenRefresher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryDispatcher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryValidationService;
import com.safralogic.backend.modules.user.application.service.user.UserPermanentPasswordService;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.fixture.UserFixture;

@ExtendWith(MockitoExtension.class)
class AuthFacadeImplTest {

    @Mock private UserAuthenticator userAuthenticator;
    @Mock private UserTokenRefresher userTokenRefresher;
    @Mock private PasswordRecoveryDispatcher passwordRecoveryDispatcher;
    @Mock private PasswordRecoveryValidationService passwordRecoveryValidationService;
    @Mock private UserFindPort userFindPort;
    @Mock private UserPermanentPasswordService userPermanentPasswordService;
    @Mock private UserLogout userLogout;
    @Mock private com.safralogic.backend.modules.user.application.service.user.RemoteWipeService remoteWipeService;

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
        when(userFindPort.findIdByLogin("user")).thenReturn("keycloak-uuid-123");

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

    @Test
    void should_HandOffToBackground_when_RecoveryIsRequestedForKnownEmail() {
        User user = UserFixture.validUser();
        when(userFindPort.findByEmail("joao.silva@email.com")).thenReturn(Optional.of(user));

        authFacade.requestPasswordRecovery("joao.silva@email.com");

        // O código e o e-mail do e-mail conhecido não rodam na requisição
        verify(passwordRecoveryDispatcher).dispatch(user, "joao.silva@email.com");
    }

    @Test
    void should_ReturnSilently_when_RecoveryIsRequestedForUnknownEmail() {
        when(userFindPort.findByEmail("ninguem@email.com")).thenReturn(Optional.empty());

        // Não pode lançar: 404 aqui entregaria a lista de contas a quem testa e-mails
        assertThatCode(() -> authFacade.requestPasswordRecovery("ninguem@email.com")).doesNotThrowAnyException();

        verifyNoInteractions(passwordRecoveryDispatcher);
    }

    @Test
    void should_ReturnSilently_when_BackgroundQueueRejectsTheTask() {
        User user = UserFixture.validUser();
        when(userFindPort.findByEmail("joao.silva@email.com")).thenReturn(Optional.of(user));
        doThrow(new TaskRejectedException("fila cheia")).when(passwordRecoveryDispatcher).dispatch(any(), any());

        // Fila cheia não pode virar 500: seria a diferença que denuncia a conta
        assertThatCode(() -> authFacade.requestPasswordRecovery("joao.silva@email.com")).doesNotThrowAnyException();
    }

    @Test
    void should_ConsumeRecoveryCodeOnlyAfterKeycloakAcceptsTheNewPassword() {
        User user = UserFixture.validUser();
        when(passwordRecoveryValidationService.validate(user.getEmail(), "123456")).thenReturn(true);
        when(userFindPort.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        authFacade.resetPassword(user.getEmail(), "123456", "NovaSenha#1");

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(userPermanentPasswordService,
                passwordRecoveryValidationService);
        order.verify(userPermanentPasswordService).setPermanentPassword(user.getKeycloakId(), "NovaSenha#1");
        order.verify(passwordRecoveryValidationService).consume(user.getEmail());
    }

    @Test
    void should_KeepRecoveryCode_when_KeycloakRefusesTheNewPassword() {
        User user = UserFixture.validUser();
        when(passwordRecoveryValidationService.validate(user.getEmail(), "123456")).thenReturn(true);
        when(userFindPort.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        doThrow(new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "senha recusada", null))
                .when(userPermanentPasswordService).setPermanentPassword(any(), any());

        assertThatThrownBy(() -> authFacade.resetPassword(user.getEmail(), "123456", "fraca"))
                .isInstanceOf(UserBusinessException.class);

        // Senha recusada não pode obrigar a pedir outro código
        org.mockito.Mockito.verify(passwordRecoveryValidationService, org.mockito.Mockito.never()).consume(any());
    }

    @Test
    void should_NotPutTheEmailInTheMessage_when_ResetFindsNoUser() {
        String email = "ana.souza@fazenda.com";
        when(passwordRecoveryValidationService.validate(email, "123456")).thenReturn(true);
        when(userFindPort.findByEmail(email)).thenReturn(Optional.empty());

        Throwable thrown = org.assertj.core.api.Assertions
                .catchThrowable(() -> authFacade.resetPassword(email, "123456", "NovaSenha#1"));

        assertThat(thrown).isInstanceOf(com.safralogic.backend.modules.user.application.exception.UserNotFoundException.class);
        assertThat(thrown.getMessage()).doesNotContain(email);
    }
}
