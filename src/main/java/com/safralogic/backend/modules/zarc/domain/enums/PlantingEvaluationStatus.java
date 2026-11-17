package com.safralogic.backend.modules.zarc.domain.enums;

/** O veredito do ZARC sobre uma data de plantio. */
public enum PlantingEvaluationStatus {
    /** O decêndio da data tem risco de 20%, 30% ou 40% na janela do talhão. */
    IN_WINDOW,
    /** O decêndio da data não tem indicação de plantio (risco 0): fora do zoneamento. */
    OUT_OF_WINDOW,
    /** Não há janela para avaliar; {@code reason} diz o que faltou. */
    UNAVAILABLE,
    /** A safra não tem plano (grupo de cultivar) para saber qual linha da tábua conferir. */
    PLAN_MISSING
}
