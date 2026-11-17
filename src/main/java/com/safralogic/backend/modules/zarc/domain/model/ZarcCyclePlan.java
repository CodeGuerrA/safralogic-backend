package com.safralogic.backend.modules.zarc.domain.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * O plano de plantio da safra: o grupo de ciclo da cultivar (Cod_Ciclo da tábua) e a data prevista. A data fora da
 * janela não é erro: o plano guarda o que o técnico decidiu, e a avaliação diz o que o ZARC acha.
 */
public record ZarcCyclePlan(int cultivarCycleCode, LocalDate plannedPlantingDate) {

    public ZarcCyclePlan {
        Objects.requireNonNull(plannedPlantingDate, "A data prevista do plantio é obrigatória");
    }
}
