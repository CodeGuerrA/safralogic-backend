package com.safralogic.backend.modules.ai.application.exception;

/**
 * O registro mudou depois da alteração do assistente: desfazer devolveria valores velhos por cima do que a
 * pessoa fez em outra tela. O desfazer é cancelado e a mensagem vai ao usuário como está.
 */
public class UndoConflictException extends RuntimeException {

    public static final String MESSAGE = "O registro mudou depois da alteração; o desfazer foi cancelado.";

    public UndoConflictException() {
        super(MESSAGE);
    }
}
