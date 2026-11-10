package com.safralogic.backend.shared.config.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * O token só vale se veio do realm do SafraLogic: assinatura e prazo não bastam quando o mesmo Keycloak
 * hospeda outro realm ou quando a chave pública é a mesma em dois ambientes.
 */
class SecurityConfigJwtIssuerTest {

    private static final String ISSUER = "http://localhost:8081/realms/safralogic-realm";

    private final OAuth2TokenValidator<Jwt> validator = SecurityConfig.jwtValidator(ISSUER);

    private static Jwt tokenFrom(String issuer, Instant expiresAt) {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("ana")
                .issuer(issuer).issuedAt(expiresAt.minusSeconds(300)).expiresAt(expiresAt).build();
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
}
