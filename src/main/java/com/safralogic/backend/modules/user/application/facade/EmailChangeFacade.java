package com.safralogic.backend.modules.user.application.facade;

import java.util.Optional;

import com.safralogic.backend.modules.user.domain.dto.EmailChangeConfirmationResult;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

/**
 * Troca de e-mail da própria conta, em duas etapas: pedir (com a senha atual) e confirmar pelos links
 * enviados aos DOIS endereços, o novo e o atual, em qualquer ordem. Até os dois confirmarem, o e-mail
 * antigo continua valendo.
 */
public interface EmailChangeFacade {

    /** Reautentica com a senha atual, guarda a troca como pendente e envia o link ao endereço novo e o link (com o "não fui eu") ao atual. */
    PendingEmailChange requestChange(String userId, String newEmail, String currentPassword);

    /** A troca pendente do usuário, se houver e ainda estiver no prazo. */
    Optional<PendingEmailChange> findPending(String userId);

    /**
     * Gasta um link de confirmação (uso único). O primeiro dos dois só marca aquele endereço; o segundo
     * conclui a troca e encerra as sessões da conta.
     */
    EmailChangeConfirmationResult confirmChange(String token);

    /** Cancela pelo "não fui eu" do e-mail enviado ao endereço atual (uso único). */
    void cancelChangeByToken(String token);

    /** Cancela a troca pendente pelo perfil do próprio usuário. */
    void cancelOwnChange(String userId);
}
