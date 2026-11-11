package com.safralogic.backend.shared.config.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * O token só vale se veio do realm do SafraLogic: assinatura e prazo não bastam quando o mesmo Keycloak
 * hospeda outro realm ou quando a chave pública é a mesma em dois ambientes. Também só vale se o cliente que o
 * emitiu (azp) é o do backend: o token de outro cliente do realm (como o admin-cli) não entra.
 */
class SecurityConfigJwtIssuerTest {

    private static final String ISSUER = "http://localhost:8081/realms/safralogic-realm";

    private static final String CLIENT = "safralogic-client";

    private final OAuth2TokenValidator<Jwt> validator = SecurityConfig.jwtValidator(ISSUER, CLIENT);

    private static Jwt tokenFrom(String issuer, Instant expiresAt) {
        return tokenFrom(issuer, expiresAt, CLIENT);
    }

    private static Jwt tokenFrom(String issuer, Instant expiresAt, String authorizedParty) {
        Jwt.Builder builder = Jwt.withTokenValue("token").header("alg", "RS256").subject("ana")
                .issuer(issuer).issuedAt(expiresAt.minusSeconds(300)).expiresAt(expiresAt);
        if (authorizedParty != null) {
            builder.claim("azp", authorizedParty);
        }
        return builder.build();
    }

    @Test
    void acceptsATokenOfTheConfiguredRealm() {
        assertThat(validator.validate(tokenFrom(ISSUER, Instant.now().plusSeconds(60))).hasErrors()).isFalse();
    }

    @Test
    void refusesATokenOfAnotherRealmEvenWithValidTime() {
        Jwt other = tokenFrom("http://localhost:8081/realms/master", Instant.now().plusSeconds(60));

        assertThat(validator.validate(other).hasErrors()).isTrue();
    }

    @Test
    void stillRefusesAnExpiredTokenOfTheRightRealm() {
        assertThat(validator.validate(tokenFrom(ISSUER, Instant.now().minusSeconds(600))).hasErrors()).isTrue();
    }

    @Test
    void refusesATokenIssuedToAnotherClientOfTheSameRealm() {
        Jwt other = tokenFrom(ISSUER, Instant.now().plusSeconds(60), "admin-cli");

        assertThat(validator.validate(other).hasErrors()).isTrue();
    }

    @Test
    void refusesATokenWithoutTheAuthorizedPartyClaim() {
        Jwt noAzp = tokenFrom(ISSUER, Instant.now().plusSeconds(60), null);

        assertThat(validator.validate(noAzp).hasErrors()).isTrue();
    }
}
