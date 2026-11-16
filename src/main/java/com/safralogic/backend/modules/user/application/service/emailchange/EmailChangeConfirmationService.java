package com.safralogic.backend.modules.user.application.service.emailchange;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.orchestrator.UpdateUserOrchestrator;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Conclui a troca quando o dono do endereço novo abre o link. O link vale uma vez e por 1 hora;
 * link desconhecido, vencido ou repetido dão a mesma resposta, sem dizer qual dos três foi. Ao
 * trocar, as sessões da conta acabam (OWASP): o próximo login já traz o e-mail novo no token.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailChangeConfirmationService {

    private final EmailChangePort emailChangePort;
    private final UpdateUserOrchestrator updateUserOrchestrator;
    private final IdentityProviderPort identityProviderPort;
    private final Clock clock;

    public User confirm(String token) {
        PendingEmailChange pending = emailChangePort.consumeByConfirmHash(EmailChangeToken.hash(token))
                .filter(found -> found.expiresAt().isAfter(Instant.now(clock)))
                .orElseThrow(() -> {
                    log.warn("Confirmação de troca de e-mail recusada: link inválido, vencido ou já usado");
                    return new UserBusinessException(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID,
                            "Link de confirmação inválido, vencido ou já usado", null);
                });

        User updated = updateUserOrchestrator.execute(pending.userId(), pending.newEmail());
        identityProviderPort.endAllSessions(updated.getKeycloakId());
        log.info("Troca de e-mail confirmada: userId={}", pending.userId());
        return updated;
    }
}
