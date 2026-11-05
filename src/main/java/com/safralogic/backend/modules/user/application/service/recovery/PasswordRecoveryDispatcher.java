package com.safralogic.backend.modules.user.application.service.recovery;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Gera e envia o código de recuperação fora da requisição. A rota forgot-password
 * responde igual com e sem conta; para isso o trabalho extra do e-mail conhecido
 * (gravar no Redis, montar e enviar o e-mail) não pode atrasar nem quebrar a
 * resposta. Falhas daqui só vão para o log.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordRecoveryDispatcher {

    private final PasswordRecoveryGenerationService passwordRecoveryGenerationService;
    private final NotificationPort notificationPort;

    @Async("emailTaskExecutor")
    public void dispatch(User user, String email) {
        try {
            String code = passwordRecoveryGenerationService.generate(email);
            notificationPort.sendRecoveryCodeNotification(user, code);
            log.info("Processo de recuperação de senha iniciado");
        } catch (Exception e) {
            // Sem relançar: a pessoa já recebeu 200 e a falha não pode virar sinal de conta existente
            log.error("Falha ao gerar ou enviar o código de recuperação: {}", e.getMessage(), e);
        }
    }
}
