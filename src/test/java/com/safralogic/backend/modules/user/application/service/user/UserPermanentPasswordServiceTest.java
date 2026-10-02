package com.safralogic.backend.modules.user.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.validator.UserPasswordValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;

/**
 * SEC-03: definir a senha do primeiro acesso é público (ainda não há token), então
 * exige a prova de que quem pede é o dono da conta — a senha temporária. A prova é
 * a mesma regra do login: a senha temporária certa cai em "troca obrigatória".
 * Toda recusa responde igual (credenciais inválidas), para não revelar se a conta
 * existe ou se já tem senha definitiva.
 */
@ExtendWith(MockitoExtension.class)
class UserPermanentPasswordServiceTest {

    private static final String ID = "kc-123";
    private static final String EMAIL = "agronomo@exemplo.com";

    @Mock private UserFindPort userFindPort;
    @Mock private UserAuthenticator userAuthenticator;
    @Mock private UserPasswordValidator userPasswordValidator;
    @Mock private IdentityProviderPort identityProviderPort;

    private UserPermanentPasswordService service;

    @BeforeEach
    void setUp() {
        service = new UserPermanentPasswordService(userFindPort, userAuthenticator, userPasswordValidator,
                identityProviderPort);
    }

    private void accountExists() {
        when(userFindPort.findByKeycloakId(ID)).thenReturn(Optional.of(User.builder().keycloakId(ID).email(EMAIL).build()));
    }

    private static UserBusinessException error(UserErrorCode code) {
        return new UserBusinessException(code, "erro", EMAIL);
    }

    @Test
    void rightTemporaryPassword_setsThePermanentOne() {
        accountExists();
        when(userAuthenticator.authenticate(EMAIL, "Temp@123")).thenThrow(error(UserErrorCode.MANDATORY_PASSWORD_CHANGE));

        service.setFirstAccessPassword(ID, "Temp@123", "Nova@1234");

        verify(userPasswordValidator).validatePasswordChange("Temp@123", "Nova@1234", EMAIL);
        verify(identityProviderPort).setPermanentPassword(ID, "Nova@1234");
    }

    @Test
    void wrongTemporaryPassword_isRefusedAndNothingChanges() {
        accountExists();
        when(userAuthenticator.authenticate(EMAIL, "chute")).thenThrow(error(UserErrorCode.AUTHENTICATION_FAILED));

        assertThatThrownBy(() -> service.setFirstAccessPassword(ID, "chute", "Nova@1234"))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode())
                                .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
        verify(identityProviderPort, never()).setPermanentPassword(anyString(), anyString());
    }

    /* Conta que já tem senha definitiva não usa este caminho: troca de senha é logada. */
    @Test
    void accountWithoutPendingTemporaryPassword_isRefusedAsInvalidCredentials() {
        accountExists();
        when(userAuthenticator.authenticate(EMAIL, "Definitiva@1")).thenReturn(null);

        assertThatThrownBy(() -> service.setFirstAccessPassword(ID, "Definitiva@1", "Nova@1234"))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode())
                                .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
        verify(identityProviderPort, never()).setPermanentPassword(anyString(), anyString());
    }

    /* Id inexistente responde igual à senha errada: a rota pública não confirma contas. */
    @Test
    void unknownAccount_isRefusedAsInvalidCredentials() {
        when(userFindPort.findByKeycloakId("nao-existe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setFirstAccessPassword("nao-existe", "Temp@123", "Nova@1234"))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode())
                                .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
        verify(userAuthenticator, never()).authenticate(anyString(), anyString());
    }
}
