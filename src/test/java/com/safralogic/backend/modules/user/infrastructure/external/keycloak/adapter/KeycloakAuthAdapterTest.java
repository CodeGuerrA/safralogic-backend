package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.representations.AccessTokenResponse;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.util.MultiValueMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakAuthenticator;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakLogout;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakTokenRefresher;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakTokenValidator;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.KeycloakRequestFactory;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakErrorAnalyzer;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakHttpExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakResponseHandler;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakUrlProvider;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.mapper.KeycloakAuthMapper;

/**
 * Cobre o caminho real do adapter até a resposta HTTP do Keycloak (RestTemplate
 * simulado): só invalid_grant vira 401; queda ou 5xx do Keycloak vira 503.
 */
class KeycloakAuthAdapterTest {

    private static final String TOKEN_URL = "http://keycloak.test/token";

    private MockRestServiceServer keycloak;
    private KeycloakAuthAdapter adapter;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        keycloak = MockRestServiceServer.createServer(restTemplate);

        KeycloakUrlProvider urlProvider = mock(KeycloakUrlProvider.class);
        when(urlProvider.getTokenUrl()).thenReturn(TOKEN_URL);
        KeycloakRequestFactory requestFactory = mock(KeycloakRequestFactory.class);
        when(requestFactory.createLoginRequest(anyString(), anyString(), anyBoolean())).thenReturn(new HttpEntity<MultiValueMap<String, String>>(null, (HttpHeaders) null));
        when(requestFactory.createRefreshTokenRequest(anyString())).thenReturn(new HttpEntity<MultiValueMap<String, String>>(null, (HttpHeaders) null));
        KeycloakAuthMapper mapper = mock(KeycloakAuthMapper.class);
        when(mapper.toAuthTokenResult(any(AccessTokenResponse.class))).thenReturn(new AuthTokenResult("access", "refresh", 300L));

        KeycloakHttpExecutor executor = new KeycloakHttpExecutor(restTemplate);
        KeycloakResponseHandler responseHandler = new KeycloakResponseHandler();
        KeycloakErrorAnalyzer analyzer = new KeycloakErrorAnalyzer();

        adapter = new KeycloakAuthAdapter(
                new KeycloakAuthenticator(urlProvider, requestFactory, responseHandler, executor),
                analyzer,
                new KeycloakTokenRefresher(new KeycloakTokenValidator(), requestFactory, urlProvider, responseHandler, analyzer, executor),
                mock(KeycloakLogout.class),
                mapper);
    }

    // ---- refresh ----

    @Test
    void should_Return401_when_RefreshTokenIsInvalidGrant() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\",\"error_description\":\"Token is not active\"}"));

        assertThatThrownBy(() -> adapter.refreshToken("expired-refresh"))
                .isInstanceOfSatisfying(UserBusinessException.class, ex -> {
                    assertThat(ex.getUserErrorCode()).isEqualTo(UserErrorCode.TOKEN_REFRESH_FAILED);
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                });
    }

    @Test
    void should_Return401_when_RefreshTokenIsBlank() {
        assertThatThrownBy(() -> adapter.refreshToken(" "))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void should_Return503_when_KeycloakIsDownOnRefresh() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(request -> {
            throw new IOException("Connection refused");
        });

        assertThatThrownBy(() -> adapter.refreshToken("valid-refresh"))
                .isInstanceOfSatisfying(KeycloakException.class,
                        ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void should_Return503_when_KeycloakRespondsServerErrorOnRefresh() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> adapter.refreshToken("valid-refresh"))
                .isInstanceOfSatisfying(KeycloakException.class,
                        ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void should_Return503_when_KeycloakRejectsClientOnRefresh() {
        // 401 invalid_client é configuração quebrada do servidor, não sessão vencida
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_client\"}"));

        assertThatThrownBy(() -> adapter.refreshToken("valid-refresh"))
                .isInstanceOfSatisfying(KeycloakException.class,
                        ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    // ---- login ----

    @Test
    void should_Return401_when_PasswordIsWrong() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\",\"error_description\":\"Invalid user credentials\"}"));

        assertThatThrownBy(() -> adapter.authenticate("ana", "wrong", false))
                .isInstanceOfSatisfying(UserBusinessException.class, ex -> {
                    assertThat(ex.getUserErrorCode()).isEqualTo(UserErrorCode.AUTHENTICATION_FAILED);
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                });
    }

    @Test
    void should_ReturnPasswordChangeRequired_when_AccountIsNotFullySetUp() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\",\"error_description\":\"Account is not fully set up\"}"));

        assertThatThrownBy(() -> adapter.authenticate("ana", "temp", false))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        ex -> assertThat(ex.getUserErrorCode()).isEqualTo(UserErrorCode.MANDATORY_PASSWORD_CHANGE));
    }

    @Test
    void should_Return503_when_KeycloakIsDownOnLogin() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(request -> {
            throw new IOException("Connection refused");
        });

        assertThatThrownBy(() -> adapter.authenticate("ana", "secret", false))
                .isInstanceOfSatisfying(KeycloakException.class, ex -> {
                    assertThat(ex.getKeycloakErrorCode()).isEqualTo(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR);
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                });
    }

    @Test
    void should_Return503_when_KeycloakRespondsServerErrorOnLogin() {
        keycloak.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> adapter.authenticate("ana", "secret", false))
                .isInstanceOfSatisfying(KeycloakException.class,
                        ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
