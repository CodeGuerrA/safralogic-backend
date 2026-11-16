package com.safralogic.backend.modules.user.application.service.emailchange;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.orchestrator.UpdateUserOrchestrator;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeConfirmationResult;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress.Outcome;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.notification.EmailChangeNotificationPort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Confirma um dos dois endereços da troca (OWASP, conta sem MFA). Cada link vale uma vez e por 1 hora;
 * link desconhecido, vencido, repetido ou de troca cancelada dão a mesma resposta, sem dizer qual foi.
 * O primeiro link usado só marca aquele endereço; o segundo, em qualquer ordem, conclui: troca o e-mail
 * e encerra as sessões da conta (o próximo login já traz o e-mail novo no token).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailChangeConfirmationService {

    private final EmailChangePort emailChangePort;
    private final UpdateUserOrchestrator updateUserOrchestrator;
    private final IdentityProviderPort identityProviderPort;
    private final UserFinderService userFinder;
    private final EmailChangeNotificationPort notificationPort;
    private final Clock clock;

    public EmailChangeConfirmationResult confirm(String token) {
        EmailChangeProgress progress = emailChangePort.confirm(EmailChangeToken.hash(token));
        if (progress.outcome() == Outcome.INVALID || !progress.pending().expiresAt().isAfter(Instant.now(clock))) {
            log.warn("Confirmação de troca de e-mail recusada: link inválido, vencido ou já usado");
            throw new UserBusinessException(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID,
                    "Link de confirmação inválido, vencido ou já usado", null);
        }
        PendingEmailChange pending = progress.pending();
        if (progress.outcome() == Outcome.WAITING_OTHER) {
            log.info("Troca de e-mail: endereço {} confirmado, falta o outro: userId={}", progress.side(),
                    pending.userId());
            return EmailChangeConfirmationResult.waitingOtherAddress();
        }

        User before = userFinder.findById(pending.userId());
        User updated = changeEmail(progress);
        notifyOldAddress(before, updated);
        boolean sessionsEnded = endSessions(updated.getKeycloakId());
        log.info("Troca de e-mail confirmada nos dois endereços: userId={}, sessionsEnded={}", pending.userId(),
                sessionsEnded);
        return EmailChangeConfirmationResult.completed(sessionsEnded);
    }

    /**
     * A troca já saiu do Redis quando chega aqui. Se a gravação falhar por problema técnico, a troca volta com o
     * prazo que restava e com o link usado de novo valendo, para a pessoa tentar outra vez; se o endereço passou a
     * ser de outra conta (4xx), tentar de novo não adianta e ela precisa pedir outra troca.
     */
    private User changeEmail(EmailChangeProgress progress) {
        PendingEmailChange pending = progress.pending();
        try {
            return updateUserOrchestrator.execute(pending.userId(), pending.newEmail());
        } catch (RuntimeException failure) {
            if (isTechnicalFailure(failure)) {
                Duration remaining = Duration.between(Instant.now(clock), pending.expiresAt());
                emailChangePort.restore(pending.withUnconfirmed(progress.side()), remaining);
                log.error("Troca de e-mail falhou por erro técnico e foi devolvida para nova tentativa: userId={}",
                        pending.userId());
            }
            throw failure;
        }
    }

    private static boolean isTechnicalFailure(RuntimeException failure) {
        return !(failure instanceof BusinessException business && business.getHttpStatus().is4xxClientError());
    }

    /**
     * Quem não pediu a troca ainda recebe aviso no endereço que acabou de perder: é por ele que fica sabendo e
     * procura o suporte. O envio é assíncrono e falha sem derrubar a troca, que já valeu.
     */
    private void notifyOldAddress(User before, User updated) {
        try {
            notificationPort.sendEmailChangeCompleted(before.getUsername(), before.getEmail(), updated.getEmail());
        } catch (RuntimeException e) {
            log.error("Falhou ao avisar o endereço antigo da troca concluída, erro={}", e.getClass().getSimpleName());
        }
    }

    /** Falhar aqui não desfaz a troca, que já valeu: a resposta avisa, e a pessoa sai nos outros aparelhos. */
    private boolean endSessions(String keycloakId) {
        try {
            return identityProviderPort.endAllSessions(keycloakId);
        } catch (RuntimeException e) {
            log.error("Falhou ao encerrar as sessões depois da troca de e-mail, erro={}", e.getClass().getSimpleName());
            return false;
        }
    }
}
