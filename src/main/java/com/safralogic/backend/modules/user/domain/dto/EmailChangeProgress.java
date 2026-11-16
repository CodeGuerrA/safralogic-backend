package com.safralogic.backend.modules.user.domain.dto;

/**
 * Resultado de gastar um link de confirmação.
 *
 * @param outcome o que o link fez
 * @param side    de qual endereço era o link (nulo se {@link Outcome#INVALID})
 * @param pending a troca (nula se {@link Outcome#INVALID}); em {@link Outcome#COMPLETED} já sem nada guardado
 */
public record EmailChangeProgress(Outcome outcome, EmailChangeSide side, PendingEmailChange pending) {

    public enum Outcome {
        /** Link desconhecido, vencido, já usado ou de uma troca que foi cancelada ou substituída. */
        INVALID,
        /** Este lado confirmou; falta o outro endereço. */
        WAITING_OTHER,
        /** Os dois confirmaram e a troca foi retirada do armazenamento: quem recebeu isto deve trocar o e-mail. */
        COMPLETED
    }

    public static EmailChangeProgress invalid() {
        return new EmailChangeProgress(Outcome.INVALID, null, null);
    }
}
