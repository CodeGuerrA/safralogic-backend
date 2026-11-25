package com.safralogic.backend.modules.agrocalculator.application.exception;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;

/**
 * A conta não sai antes da escolha da pessoa, como na calculadora da tela: leva a fase que falta, a pergunta e as
 * opções (título e detalhe, na ordem em que a tela as numera), para quem chamou mostrar a lista. Não é erro: é a
 * próxima fase.
 */
public class SoilChoiceRequiredException extends RuntimeException {

    private final SoilChoicePhase phase;
    private final List<SoilChoiceOption> options;

    public SoilChoiceRequiredException(SoilChoicePhase phase, String question, List<SoilChoiceOption> options) {
        super(question, null, false, false);
        this.phase = phase;
        this.options = List.copyOf(options);
    }

    public SoilChoicePhase phase() {
        return phase;
    }

    public String question() {
        return getMessage();
    }

    public List<SoilChoiceOption> options() {
        return options;
    }
}
