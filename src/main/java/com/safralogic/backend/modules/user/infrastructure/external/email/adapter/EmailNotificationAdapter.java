package com.safralogic.backend.modules.user.infrastructure.external.email.adapter;

import java.time.Duration;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.infrastructure.external.email.config.WebLinksProperties;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeConfirmationContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeNoticeContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.RecoveryCodeEmailContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.WelcomeEmailContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.service.EmailStrategyExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeConfirmationEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeNoticeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.RecoveryCodeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.WelcomeEmailStrategy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter que implementa {@link NotificationPort} utilizando email como canal
 * de notificacao.
 *
 * <p>
 * Faz a ponte entre a camada de dominio e a infraestrutura de email,
 * convertendo entidades de dominio ({@link User}) em DTOs de email
 * ({@link WelcomeEmailContent}, {@link RecoveryCodeEmailContent}) e delegando
 * o envio ao {@link EmailStrategyExecutor} com a estrategia apropriada.
 * </p>
 *
 * <p>
 * Todos os metodos sao executados de forma assincrona via
 * {@code @Async("emailTaskExecutor")},
 * nao bloqueando a thread principal da requisicao HTTP.
 * </p>
 *
 * @see NotificationPort
 * @see EmailStrategyExecutor
 * @see WelcomeEmailStrategy
 * @see RecoveryCodeEmailStrategy
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailNotificationAdapter implements NotificationPort {

    private final EmailStrategyExecutor emailStrategyExecutor;
    private final WelcomeEmailStrategy welcomeEmailStrategy;
    private final RecoveryCodeEmailStrategy recoveryCodeEmailStrategy;
    private final EmailChangeConfirmationEmailStrategy emailChangeConfirmationEmailStrategy;
    private final EmailChangeNoticeEmailStrategy emailChangeNoticeEmailStrategy;
    private final WebLinksProperties webLinks;

    /**
     * Envia notificacao de boas-vindas com a senha temporaria do usuario.
     *
     * @param user              usuario recem-criado
     * @param temporaryPassword senha temporaria gerada para o primeiro acesso
     */
    @Async("emailTaskExecutor")
    @Override
    public void sendWelcomeNotification(User user, String temporaryPassword) {
        WelcomeEmailContent dto = new WelcomeEmailContent(user.getUsername(), temporaryPassword);
        sendNotification("boas-vindas", user.getEmail(), welcomeEmailStrategy, dto);
    }

    /**
     * Envia notificacao com o codigo de recuperacao de senha.
     *
     * @param user         usuario que solicitou a recuperacao
     * @param recoveryCode codigo de 6 digitos para redefinir a senha
     */
    @Async("emailTaskExecutor")
    @Override
    public void sendRecoveryCodeNotification(User user, String recoveryCode) {
        RecoveryCodeEmailContent dto = new RecoveryCodeEmailContent(user.getUsername(), recoveryCode);
        sendNotification("codigo de recuperacao", user.getEmail(), recoveryCodeEmailStrategy, dto);
    }

    /**
     * Envia ao endereco NOVO o link que confirma a troca de email.
     *
     * @param user         usuario dono da conta (o nome vai no texto)
     * @param newEmail     endereco que vai receber o email
     * @param confirmToken token de uso unico do link
     * @param validity     prazo do link
     */
    @Async("emailTaskExecutor")
    @Override
    public void sendEmailChangeConfirmation(User user, String newEmail, String confirmToken, Duration validity) {
        EmailChangeConfirmationContent dto = new EmailChangeConfirmationContent(
                user.getUsername(), webLinks.link("/confirmar-email", confirmToken), validity.toMinutes());
        sendNotification("confirmacao de troca de email", newEmail, emailChangeConfirmationEmailStrategy, dto);
    }

    /**
     * Avisa o endereco ANTIGO (o email atual do usuario) de que a troca foi pedida.
     *
     * @param user        usuario dono da conta
     * @param newEmail    endereco para o qual a troca foi pedida
     * @param cancelToken token de uso unico do link de cancelamento
     * @param validity    prazo do pedido
     */
    @Async("emailTaskExecutor")
    @Override
    public void sendEmailChangeNotice(User user, String newEmail, String cancelToken, Duration validity) {
        EmailChangeNoticeContent dto = new EmailChangeNoticeContent(
                user.getUsername(), newEmail, webLinks.link("/cancelar-troca-de-email", cancelToken),
                validity.toMinutes());
        sendNotification("aviso de troca de email", user.getEmail(), emailChangeNoticeEmailStrategy, dto);
    }

    /**
     * Metodo generico que delega o envio de qualquer tipo de notificacao por email.
     *
     * @param notificationType descricao do tipo de notificacao (para logging)
     * @param email            endereco de email do destinatario
     * @param strategy         estrategia de email a ser executada
     * @param dto              conteudo tipado do email
     * @param <T>              tipo do DTO de conteudo do email
     */
    private <T> void sendNotification(String notificationType, String email, EmailStrategy<T> strategy, T dto) {
        log.info("Iniciando envio de notificacao de {}", notificationType);
        log.debug("Email destino: {}", email);
        emailStrategyExecutor.execute(email, strategy, dto);
        log.info("Email de {} enviado com sucesso", notificationType);
    }
}
