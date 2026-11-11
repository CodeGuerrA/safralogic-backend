package com.safralogic.backend.modules.user.application.service.recovery;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.user.domain.port.auth.PasswordRecoveryCodePort;

class PasswordRecoveryValidationServiceTest {

    private static final String EMAIL = "ana@email.com";

    private InMemoryCodePort port;
    private PasswordRecoveryValidationService service;

    @BeforeEach
    void setUp() {
        port = new InMemoryCodePort();
        service = new PasswordRecoveryValidationService(port);
        port.save(EMAIL, "123456", Duration.ofMinutes(10));
    }

    @Test
    void should_AcceptCode_when_CodeIsCorrect() {
        assertThat(service.validate(EMAIL, "123456")).isTrue();
    }

    @Test
    void should_KeepCode_when_CodeIsOnlyValidated() {
        service.validate(EMAIL, "123456");

        // Quem consome é o chamador, depois que o Keycloak aceitar a senha nova
        assertThat(service.validate(EMAIL, "123456")).isTrue();
    }

    @Test
    void should_ConsumeCode_when_CallerConsumesIt() {
        service.validate(EMAIL, "123456");
        service.consume(EMAIL);

        assertThat(service.validate(EMAIL, "123456")).isFalse();
    }

    @Test
    void should_AcceptCode_when_FourWrongGuessesCameBefore() {
        for (int i = 0; i < 4; i++) {
            assertThat(service.validate(EMAIL, "000000")).isFalse();
        }

        assertThat(service.validate(EMAIL, "123456")).isTrue();
    }

    @Test
    void should_InvalidateCode_when_FiveWrongGuessesWereMade() {
        for (int i = 0; i < 5; i++) {
            assertThat(service.validate(EMAIL, "000000")).isFalse();
        }

        // Mesmo o código certo morreu: quem adivinha não ganha tentativa nova
        assertThat(service.validate(EMAIL, "123456")).isFalse();
    }

    @Test
    void should_KeepCounting_when_NewCodeIsGenerated() {
        for (int i = 0; i < 5; i++) {
            service.validate(EMAIL, "000000");
        }

        // Pedir código novo não devolve tentativas: o certo também é recusado
        port.save(EMAIL, "654321", Duration.ofMinutes(10));

        assertThat(service.validate(EMAIL, "654321")).isFalse();
    }

    @Test
    void should_KeepCounter_when_LimitInvalidatesCode() {
        for (int i = 0; i < 6; i++) {
            service.validate(EMAIL, "000000");
        }

        assertThat(port.get(EMAIL)).isNull();
        assertThat(port.attempts.get(EMAIL)).isGreaterThanOrEqualTo(6);
    }

    @Test
    void should_ResetCounter_when_CodeIsConsumed() {
        service.validate(EMAIL, "000000");
        service.validate(EMAIL, "123456");
        service.consume(EMAIL);

        assertThat(port.attempts).doesNotContainKey(EMAIL);
    }

    @Test
    void should_CountAttemptsPerEmail_when_AnotherEmailIsGuessed() {
        port.save("bia@email.com", "111111", Duration.ofMinutes(10));
        for (int i = 0; i < 5; i++) {
            service.validate(EMAIL, "000000");
        }

        assertThat(service.validate("bia@email.com", "111111")).isTrue();
    }

    /** Porta em memória: guarda o código e, quando existir, o contador de tentativas. */
    private static class InMemoryCodePort implements PasswordRecoveryCodePort {
        private final Map<String, String> codes = new HashMap<>();
        private final Map<String, Integer> attempts = new HashMap<>();

        @Override
        public void save(String email, String code, Duration ttl) {
            codes.put(email, code);
        }

        @Override
        public String get(String email) {
            return codes.get(email);
        }

        @Override
        public int incrementAttempts(String email) {
            return attempts.merge(email, 1, Integer::sum);
        }

        @Override
        public void clearAttempts(String email) {
            attempts.remove(email);
        }

        @Override
        public void delete(String email) {
            codes.remove(email);
        }
    }
}
