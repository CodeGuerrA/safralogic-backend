package com.safralogic.backend.modules.user.application.service.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lê {@code sub} e {@code iat} do refresh token SEM verificar a assinatura.
 *
 * <p>O token não é confiável aqui e o resultado só serve para decidir recusar, nunca para autorizar:
 * a verificação de verdade continua sendo do Keycloak. Um token forjado com o {@code sub} de alguém e
 * {@code iat} antigo só consegue descobrir um booleano (esta conta tem pedido de limpeza?), e quem já
 * sabe o {@code sub} da vítima. Por isso toda falha de leitura devolve vazio e o fluxo segue como era:
 * nada de 500, e o token nunca vai para o log.
 *
 * <p>Fonte dos campos: documentação do Keycloak 26 confirma {@code iat} em tokens de acesso e de ação
 * e que o {@code sub} do refresh token pode faltar (claim opcional desde a 25). Que o refresh token e
 * o offline carreguem {@code iat} e {@code sub} NÃO foi confirmado na documentação; ver o relatório.
 */
public final class UnverifiedTokenClaims {

    private static final int MAX_TOKEN_LENGTH = 16_384;
    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    public record Claims(String subject, Instant issuedAt) {
    }

    private UnverifiedTokenClaims() {
    }

    public static Optional<Claims> read(String token) {
        try {
            if (token == null || token.length() > MAX_TOKEN_LENGTH) {
                return Optional.empty();
            }
            // Sem limite no split, como o Keycloak: pontos no fim não mudam o token.
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode json = MAPPER.readTree(new String(payload, StandardCharsets.UTF_8));
            JsonNode sub = json.get("sub");
            JsonNode iat = json.get("iat");
            if (sub == null || !sub.isTextual() || sub.asText().isBlank() || iat == null || !iat.isIntegralNumber()) {
                return Optional.empty();
            }
            // iat é época em segundos, sempre UTC (RFC 7519, NumericDate).
            return Optional.of(new Claims(sub.asText(), Instant.ofEpochSecond(iat.asLong())));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
