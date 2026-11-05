package com.safralogic.backend.modules.user;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.UserResource;
import org.mockito.InOrder;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.facade.AuthFacadeImpl;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.auth.UserLogout;
import com.safralogic.backend.modules.user.application.service.auth.UserTokenRefresher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryGenerationService;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryValidationService;
import com.safralogic.backend.modules.user.application.service.user.UserInitialPasswordService;
import com.safralogic.backend.modules.user.application.service.user.UserPasswordChangeService;
import com.safralogic.backend.modules.user.application.service.user.UserPermanentPasswordService;
import com.safralogic.backend.modules.user.application.validator.UserPasswordValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter.KeycloakIdentityProviderAdapter;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin.KeycloakPermanentPassword;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.CredentialFactory;

import jakarta.ws.rs.InternalServerErrorException;

/**
 * Depois de trocar ou redefinir a senha, o Keycloak mantém válido o refresh token
 * offline do app (a troca de senha sozinha não o invalida; confirmado no Keycloak
 * 26.0.7). Cada caminho que muda senha precisa encerrar as sessões do usuário
 * (POST users/{id}/logout, que move o notBefore), e falha nesse encerramento não
 * pode desfazer a troca nem virar erro para a pessoa.
 *
 * Os serviços e o adaptador são reais; só o Keycloak, o login e a busca de usuário
 * são simulados.
 */
class PasswordChangeSessionRevocationTest {

    private static final String KEYCLOAK_ID = "kc-123";
    private static final String EMAIL = "agronomo@exemplo.com";
    private static final String NEW_PASSWORD = "NovaSenha-Teste-1";

    private UserFindPort userFindPort;
    private UserAuthenticator userAuthenticator;
    private UserPasswordValidator userPasswordValidator;
    private UserResource userResource;
    private KeycloakIdentityProviderAdapter identityProvider;

    @BeforeEach
    void setUp() {
        Keycloak keycloak = mock(Keycloak.class, RETURNS_DEEP_STUBS);
        userResource = mock(UserResource.class);
        when(keycloak.realm("realm").users().get(KEYCLOAK_ID)).thenReturn(userResource);

        KeycloakPropertiesClient properties = new KeycloakPropertiesClient("http://kc", "realm", "client", "secret",
                "password");
        KeycloakPermanentPassword permanentPassword = new KeycloakPermanentPassword(keycloak, properties,
                new CredentialFactory());
        identityProvider = new KeycloakIdentityProviderAdapter(null, null, null, null, permanentPassword);

        userFindPort = mock(UserFindPort.class);
        userAuthenticator = mock(UserAuthenticator.class);
        userPasswordValidator = mock(UserPasswordValidator.class);
        when(userFindPort.findByKeycloakId(KEYCLOAK_ID))
                .thenReturn(Optional.of(User.builder().keycloakId(KEYCLOAK_ID).email(EMAIL).build()));
    }

    private void verifySessionsEndedAfterReset() {
        InOrder order = inOrder(userResource);
        order.verify(userResource).resetPassword(any());
        order.verify(userResource).logout();
    }

    private UserPermanentPasswordService permanentPasswordService() {
        return new UserPermanentPasswordService(userFindPort, userAuthenticator, userPasswordValidator,
                identityProvider);
    }

    @Test
    void should_EndSessions_when_AuthenticatedUserChangesPassword() {
        new UserPasswordChangeService(userAuthenticator, userFindPort, identityProvider, userPasswordValidator)
                .changePassword(KEYCLOAK_ID, "SenhaAtual-1", NEW_PASSWORD);

        verifySessionsEndedAfterReset();
    }

    @Test
    void should_EndSessions_when_FirstAccessPasswordIsSet() {
        doThrow(new UserBusinessException(UserErrorCode.MANDATORY_PASSWORD_CHANGE, "troca", EMAIL))
                .when(userAuthenticator).authenticate(EMAIL, "Temporaria-1");

        permanentPasswordService().setFirstAccessPassword(KEYCLOAK_ID, "Temporaria-1", NEW_PASSWORD);

        verifySessionsEndedAfterReset();
    }

    @Test
    void should_EndSessions_when_PasswordIsResetWithRecoveryCode() {
        PasswordRecoveryValidationService recoveryValidation = mock(PasswordRecoveryValidationService.class);
        when(recoveryValidation.validate(EMAIL, "123456")).thenReturn(true);
        when(userFindPort.findByEmail(EMAIL))
                .thenReturn(Optional.of(User.builder().keycloakId(KEYCLOAK_ID).email(EMAIL).build()));
        AuthFacadeImpl authFacade = new AuthFacadeImpl(userAuthenticator, mock(UserTokenRefresher.class),
                mock(PasswordRecoveryGenerationService.class), recoveryValidation, userFindPort,
                permanentPasswordService(), mock(NotificationPort.class), mock(UserLogout.class));

        authFacade.resetPassword(EMAIL, "123456", NEW_PASSWORD);

        verifySessionsEndedAfterReset();
    }

    @Test
    void should_EndSessions_when_InitialPasswordIsSetByUsername() {
        when(userFindPort.findIdByUsername("agronomo")).thenReturn(KEYCLOAK_ID);

        new UserInitialPasswordService(identityProvider, userFindPort).setInitialPassword("agronomo", NEW_PASSWORD);

        verifySessionsEndedAfterReset();
    }

    @Test
    void should_KeepPasswordChangeAndNotFail_when_EndingSessionsFails() {
        doThrow(new InternalServerErrorException("keycloak fora do ar")).when(userResource).logout();
        when(userFindPort.findIdByUsername(anyString())).thenReturn(KEYCLOAK_ID);

        assertThatCode(() -> new UserInitialPasswordService(identityProvider, userFindPort)
                .setInitialPassword("agronomo", NEW_PASSWORD)).doesNotThrowAnyException();

        verify(userResource).resetPassword(any());
    }

    @Test
    void should_NotEndSessions_when_PasswordResetFails() {
        doThrow(new InternalServerErrorException("falhou")).when(userResource).resetPassword(any());
        when(userFindPort.findIdByUsername(anyString())).thenReturn(KEYCLOAK_ID);

        assertThatThrownBy(() -> new UserInitialPasswordService(identityProvider, userFindPort)
                .setInitialPassword("agronomo", NEW_PASSWORD)).isInstanceOf(RuntimeException.class);

        verify(userResource, never()).logout();
    }
}
