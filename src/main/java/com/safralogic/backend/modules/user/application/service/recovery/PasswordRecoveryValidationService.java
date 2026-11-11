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

    // Código de 6 dígitos tem 1 milhão de combinações: sem teto, dá para adivinhar
    // trocando o IP. 5 tentativas por e-mail na janela (1 h) valem entre códigos
    // diferentes, deixando o ataque em 5 em 1.000.000 por hora.
    private static final int MAX_ATTEMPTS = 5;

    private final PasswordRecoveryCodePort passwordRecoveryCodePort;

    public boolean validate(String email, String code) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        String storedCode = passwordRecoveryCodePort.get(normalizedEmail);

        if (storedCode == null) {
            log.warn("Código de recuperação não encontrado ou expirado");
            log.debug("Email afetado: {}", normalizedEmail);
            return false;
        }

        // Conta ANTES de comparar: o incremento é atômico, então requisições simultâneas
        // também esbarram no teto, e a tentativa do código certo também gasta cota.
        if (passwordRecoveryCodePort.incrementAttempts(normalizedEmail) > MAX_ATTEMPTS) {
            // Só o código morre; o contador fica até a janela expirar (não reabre tentativas)
            passwordRecoveryCodePort.delete(normalizedEmail);
            log.warn("Código de recuperação invalidado por excesso de tentativas");
            log.debug("Email afetado: {}", normalizedEmail);
            return false;
        }

        if (!storedCode.equals(code)) {
            log.warn("Código de recuperação inválido fornecido");
            log.debug("Email afetado: {}", normalizedEmail);
            return false;
        }

        return true;
    }

    /**
     * Gasta o código. Quem chama só o faz depois que o Keycloak aceitar a senha nova: senha recusada
     * (política do realm) não pode obrigar a pessoa a pedir outro código.
     */
    public void consume(String email) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        passwordRecoveryCodePort.delete(normalizedEmail);
        passwordRecoveryCodePort.clearAttempts(normalizedEmail);
    }
}
