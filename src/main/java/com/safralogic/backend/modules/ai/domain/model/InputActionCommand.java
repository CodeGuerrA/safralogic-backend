package com.safralogic.backend.modules.ai.domain.model;

import com.safralogic.backend.modules.ai.domain.enums.RequiredInput;

/**
 * O comando guardado na ação pendente, com o que a pessoa digita no cartão. Quem o monta sabe o que precisa e como
 * conferir; quem o guarda e executa ({@code PendingActionService}) só pergunta, sem saber o que é um CPF.
 */
public interface InputActionCommand {

    /** O que a pessoa precisa digitar no cartão, ou nulo quando o clique basta. */
    RequiredInput requiredInput();

    /** Se a entrada serve. Falso deixa a ação esperando o clique, sem gravar nada, para a pessoa corrigir. */
    boolean accepts(ActionInput input);

    /** Grava de verdade, com a entrada já aceita. Erro de negócio sobe como exceção e vira "falhou" para a pessoa. */
    ActionResult execute(ActionInput input);

    /** O comando que não precisa de entrada: aceita qualquer clique e ignora o corpo. */
    static InputActionCommand withoutInput(ActionCommand command) {
        return new InputActionCommand() {
            @Override
            public RequiredInput requiredInput() {
                return null;
            }

            @Override
            public boolean accepts(ActionInput input) {
                return true;
            }

            @Override
            public ActionResult execute(ActionInput input) {
                return command.execute();
            }
        };
    }
}
