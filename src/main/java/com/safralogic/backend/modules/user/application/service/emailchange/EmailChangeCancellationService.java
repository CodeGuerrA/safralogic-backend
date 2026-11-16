package com.safralogic.backend.modules.user.application.service.emailchange;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Cancela a troca pendente: pelo link do aviso (e-mail antigo) ou pelo botão do próprio perfil. */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailChangeCancellationService {

    private final EmailChangePort emailChangePort;
    private final Clock clock;

    public void cancelByToken(String token) {
        emailChangePort.consumeByCancelHash(EmailChangeToken.hash(token))
                .filter(found -> found.expiresAt().isAfter(Instant.now(clock)))
                .orElseThrow(() -> {
                    log.warn("Cancelamento de troca de e-mail recusado: link inválido, vencido ou já usado");
                    return new UserBusinessException(UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID,
                            "Link de cancelamento inválido, vencido ou já usado", null);
                });
        log.warn("Troca de e-mail cancelada pelo link do aviso");
    }

    public void cancelOwn(String userId) {
        emailChangePort.discard(userId);
        log.info("Troca de e-mail cancelada pelo próprio usuário: userId={}", userId);
    }
}
