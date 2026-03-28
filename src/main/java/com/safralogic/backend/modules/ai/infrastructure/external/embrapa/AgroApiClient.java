package com.safralogic.backend.modules.ai.infrastructure.external.embrapa;

import java.time.Instant;
import java.util.Base64;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

@Slf4j
@Component
public class AgroApiClient {

    private static final int TOKEN_EXPIRY_MARGIN_SECONDS = 60;

    private final AgroApiProperties props;
    private final RestClient restClient;

    private String cachedToken;
    private long tokenExpiresAt;

    @Autowired
    public AgroApiClient(AgroApiProperties props, RestClient.Builder restClientBuilder) {
        this.props = props;
        this.restClient = restClientBuilder.build();
    }

    // Constructor for tests
    AgroApiClient(AgroApiProperties props, RestClient restClient) {
        this.props = props;
        this.restClient = restClient;
    }

    // Test helper to inject token
    void injectTokenForTest(String token, long expiresAt) {
        this.cachedToken = token;
        this.tokenExpiresAt = expiresAt;
    }

    public String getValidToken() {
        long nowSeconds = Instant.now().getEpochSecond();
        if (cachedToken != null && tokenExpiresAt > nowSeconds + TOKEN_EXPIRY_MARGIN_SECONDS) {
            return cachedToken;
        }
        return fetchNewToken();
    }

    private String fetchNewToken() {
        String credentials = Base64.getEncoder().encodeToString(
                (props.clientId() + ":" + props.clientSecret()).getBytes());

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");

        try {
            AgroApiTokenResponse token = restClient.post()
                    .uri(props.tokenUrl())
                    .header("Authorization", "Basic " + credentials)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(AgroApiTokenResponse.class);

            if (token == null || token.accessToken() == null) {
                throw new AiIntegrationException("Token OAuth2 da AgroAPI retornou vazio");
            }

            this.cachedToken = token.accessToken();
            this.tokenExpiresAt = Instant.now().getEpochSecond() + token.expiresIn();
            log.debug("AgroAPI token renovado, expira em {}s", token.expiresIn());
            return this.cachedToken;
        } catch (AiIntegrationException e) {
            throw e;
        } catch (Exception e) {
            throw new AiIntegrationException("Falha ao obter token OAuth2 da AgroAPI: " + e.getMessage(), e);
        }
    }
}
