package com.safralogic.backend.modules.agrocalculator.domain.enums;

/** A fase da calculadora do talhão que ainda espera a escolha da pessoa, na ordem da tela. */
public enum SoilChoicePhase {
    /** Qual laudo lido do talhão. */
    REPORT,
    /** Qual camada ou amostra do laudo, quando há mais de uma. */
    LAYER,
    /** Qual método de calagem, quando a região aceita mais de um. */
    METHOD
}
