package com.safralogic.backend.modules.user.application.service.recovery;

import java.security.SecureRandom;
import java.time.Duration;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.port.auth.PasswordRecoveryCodePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordRecoveryGenerationService {

    private final PasswordRecoveryCodePort passwordRecoveryCodePort;
    private final SecureRandom random = new SecureRandom();
    private static final Duration CODE_EXPIRATION = Duration.ofMinutes(10); // 10 minutos expira o codigo

    public String generate(String email) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        String code = String.format("%06d", random.nextInt(1000000));
        passwordRecoveryCodePort.save(normalizedEmail, code, CODE_EXPIRATION);
        log.info("Código de recuperação gerado para o email: {}", normalizedEmail);
        return code;
    }
}
