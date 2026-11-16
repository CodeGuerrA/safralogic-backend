package com.safralogic.backend.modules.user.application.facade;

import java.util.Optional;

import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

/**
 * Troca de e-mail da própria conta, em duas etapas: pedir (com a senha atual) e confirmar pelo link
 * enviado ao endereço novo. Até confirmar, o e-mail antigo continua valendo.
 */
public interface EmailChangeFacade {

    /** Reautentica com a senha atual, guarda a troca como pendente e envia os dois e-mails. */
    PendingEmailChange requestChange(String userId, String newEmail, String currentPassword);

    /** A troca pendente do usuário, se houver e ainda estiver no prazo. */
    Optional<PendingEmailChange> findPending(String userId);

    /** Conclui a troca pelo link de confirmação (uso único) e encerra as sessões da conta. */
    void confirmChange(String token);

    /** Cancela pelo link do aviso enviado ao e-mail antigo (uso único). */
    void cancelChangeByToken(String token);

    /** Cancela a troca pendente pelo perfil do próprio usuário. */
    void cancelOwnChange(String userId);
}
