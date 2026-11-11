package com.safralogic.backend.modules.user.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

/**
 * O Keycloak recusa senha abaixo do tamanho da política do realm. A API tem de recusar antes, com 400 e a
 * mensagem do campo, em vez de aceitar o pedido e devolver o erro do Keycloak.
 */
class ResetPasswordRequestPasswordLengthTest {

    private static final String MESSAGE = "A senha deve ter entre 8 e 100 caracteres";
    private static final Pattern REALM_LENGTH = Pattern.compile("\"passwordPolicy\"\\s*:\\s*\"[^\"]*length\\((\\d+)\\)");

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Map<String, String> violations(String newPassword) {
        ResetPasswordRequest request = new ResetPasswordRequest("ana@fazenda.com", "123456", newPassword);
        Map<String, String> result = new TreeMap<>();
        for (ConstraintViolation<ResetPasswordRequest> violation : validator.validate(request)) {
            result.put(violation.getPropertyPath().toString(), violation.getMessage());
        }
        return result;
    }

    private static int realmMinimumLength() throws IOException {
        Matcher matcher = REALM_LENGTH.matcher(Files.readString(Path.of("keycloak/realm-export.json")));
        assertThat(matcher.find()).as("o realm tem de declarar length(N) na política de senha").isTrue();
        return Integer.parseInt(matcher.group(1));
    }

    @Test
    void should_RefusePasswordShorterThanTheRealmPolicy() throws IOException {
        String tooShort = "a".repeat(realmMinimumLength() - 1);

        assertThat(violations(tooShort)).containsEntry("newPassword", MESSAGE);
    }

    @Test
    void should_AcceptPasswordWithTheRealmMinimumLength() throws IOException {
        String shortestAccepted = "a".repeat(realmMinimumLength());

        assertThat(violations(shortestAccepted)).isEmpty();
    }

    @Test
    void should_RefusePasswordAbove100Characters() {
        assertThat(violations("a".repeat(101))).containsEntry("newPassword", MESSAGE);
    }
}
