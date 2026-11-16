package com.safralogic.backend.modules.ai.application.exception;

/** O registro mudou entre o cartão de Confirmar e o clique: a proposta mostrava um "antes" que já não vale. */
public class StaleProposalException extends RuntimeException {

    public static final String MESSAGE = "O registro mudou depois da proposta; peça a alteração de novo.";

    public StaleProposalException() {
        super(MESSAGE);
    }
}
