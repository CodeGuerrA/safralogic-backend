package com.safralogic.backend.modules.user.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.user.api.dto.request.LoginRequest;
import com.safralogic.backend.modules.user.api.dto.request.RefreshTokenRequest;
import com.safralogic.backend.modules.user.api.dto.response.LoginResponse;
import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.facade.AuthFacade;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthFacade authFacade;

    @InjectMocks
    private AuthController authController;

    @Test
    void should_ReturnTokens_when_LoginSucceeds() {
        // Arrange
        LoginRequest request = new LoginRequest("user", "pass");
        when(authFacade.login("user", "pass", false))
                .thenReturn(new AuthLoginResult.Success("access-token", "refresh-token", 3600L));

        // Act
        ResponseEntity<LoginResponse> response = authController.login(request);

        // Assert
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().isPasswordChangeRequired()).isFalse();
        assertThat(response.getBody().accessToken()).isEqualTo("access-token");
        assertThat(response.getBody().userId()).isNull();
    }

    @Test
    void should_Return428_when_TemporaryPasswordDetected() {
        // Arrange
        LoginRequest request = new LoginRequest("user", "temp-pass");
        when(authFacade.login("user", "temp-pass", false))
                .thenReturn(new AuthLoginResult.PasswordChangeRequired("keycloak-uuid-123"));

        // Act
        ResponseEntity<LoginResponse> response = authController.login(request);

        // Assert
        assertThat(response.getStatusCode().value()).isEqualTo(428);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().isPasswordChangeRequired()).isTrue();
        assertThat(response.getBody().userId()).isEqualTo("keycloak-uuid-123");
        assertThat(response.getBody().accessToken()).isNull();
    }

    @Test
    void should_RethrowException_when_AuthenticationFails() {
        // Arrange
        LoginRequest request = new LoginRequest("user", "wrong-pass");
        UserBusinessException authException = new UserBusinessException(
                UserErrorCode.AUTHENTICATION_FAILED,
                "Credenciais inválidas",
                "user");
        when(authFacade.login("user", "wrong-pass", false)).thenThrow(authException);

        // Act & Assert
        assertThatThrownBy(() -> authController.login(request))
                .isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> assertThat(((UserBusinessException) ex).getUserErrorCode())
                        .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
    }

    @Test
    void should_PassOfflineAccessTrue_when_RequestAsksForIt() {
        LoginRequest request = new LoginRequest("user", "pass", true);
        when(authFacade.login("user", "pass", true))
                .thenReturn(new AuthLoginResult.Success("access", "refresh", 300L));

        ResponseEntity<LoginResponse> response = authController.login(request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(authFacade).login("user", "pass", true);
    }

    @Test
    void should_AskBrowserToClearSiteData_when_LogoutSucceeds() {
        ResponseEntity<Void> response = authController.logout(new RefreshTokenRequest("refresh"));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        // Diretivas entre aspas: sem elas o navegador ignora o cabeçalho (gramática quoted-string).
        assertThat(response.getHeaders().getFirst("Clear-Site-Data"))
                .isEqualTo("\"cache\", \"cookies\", \"storage\"");
        verify(authFacade).logout("refresh");
    }

    @Test
    void should_PassOfflineAccessFalse_when_FieldIsAbsent() {
        LoginRequest request = new LoginRequest("user", "pass");
        when(authFacade.login("user", "pass", false))
                .thenReturn(new AuthLoginResult.Success("access", "refresh", 300L));

        authController.login(request);

        verify(authFacade).login("user", "pass", false);
    }
}
