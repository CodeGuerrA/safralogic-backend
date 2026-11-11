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

    /** Token e validade juntos num objeto imutável: quem lê nunca vê um token com a validade de outro. */
    private record CachedToken(String value, long expiresAt) {
    }

    private volatile CachedToken cached;

    /** restClient: o cliente da Embrapa, com prazo (AiConfig.restClient). */
    @Autowired
    public AgroApiClient(AgroApiProperties props, RestClient restClient) {
        this.props = props;
        this.restClient = restClient;
    }

    public String getValidToken() {
        CachedToken current = cached;
        if (isUsable(current)) {
            return current.value();
        }
        return renewToken();
    }

    private static boolean isUsable(CachedToken token) {
        return token != null
                && token.expiresAt() > Instant.now().getEpochSecond() + TOKEN_EXPIRY_MARGIN_SECONDS;
    }

    /** Uma renovação por vez: as demais threads esperam e reaproveitam o token que a primeira buscou. */
    private synchronized String renewToken() {
        CachedToken current = cached;
        if (isUsable(current)) {
            return current.value();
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

            this.cached = new CachedToken(token.accessToken(), Instant.now().getEpochSecond() + token.expiresIn());
            log.debug("AgroAPI token renovado, expira em {}s", token.expiresIn());
            return token.accessToken();
        } catch (AiIntegrationException e) {
            throw e;
        } catch (Exception e) {
            throw new AiIntegrationException("Falha ao obter token OAuth2 da AgroAPI: " + e.getMessage(), e);
        }
    }
}
