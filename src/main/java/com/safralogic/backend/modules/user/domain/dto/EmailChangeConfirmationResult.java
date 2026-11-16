package com.safralogic.backend.modules.user.domain.dto;

/**
 * O que a pessoa precisa saber depois de abrir um link de confirmação.
 *
 * @param completed     os dois endereços confirmaram e o e-mail da conta já mudou
 * @param sessionsEnded as sessões da conta foram encerradas; falso se a troca valeu mas o encerramento
 *                      falhou (a pessoa precisa sair nos outros aparelhos). Sem sentido se não concluída.
 */
public record EmailChangeConfirmationResult(boolean completed, boolean sessionsEnded) {

    public static EmailChangeConfirmationResult waitingOtherAddress() {
        return new EmailChangeConfirmationResult(false, false);
    }

    public static EmailChangeConfirmationResult completed(boolean sessionsEnded) {
        return new EmailChangeConfirmationResult(true, sessionsEnded);
    }
}
