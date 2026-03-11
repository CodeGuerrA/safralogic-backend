package com.safralogic.backend.modules.user.application.service.recovery;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.port.auth.PasswordRecoveryCodePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordRecoveryValidationService {

    private final PasswordRecoveryCodePort passwordRecoveryCodePort;

    public boolean validate(String email, String code) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        String storedCode = passwordRecoveryCodePort.get(normalizedEmail);

        if (storedCode == null) {
            log.warn("Código de recuperação não encontrado ou expirado");
            log.debug("Email afetado: {}", normalizedEmail);
            return false;
        }

        if (!storedCode.equals(code)) {
            log.warn("Código de recuperação inválido fornecido");
            log.debug("Email afetado: {}", normalizedEmail);
            return false;
        }

        passwordRecoveryCodePort.delete(normalizedEmail);
        return true;
    }
}
