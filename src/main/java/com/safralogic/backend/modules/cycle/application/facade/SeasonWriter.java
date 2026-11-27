package com.safralogic.backend.modules.cycle.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;

/** Papel de quem inicia a safra e lança a colheita (hoje, o assistente); confere o dono em cada chamada. */
public interface SeasonWriter {

    /** Inicia a safra do talhão com a cultura dele; {@code startedOn} nulo vale hoje. */
    SeasonView startSeason(Long fieldId, String userId, LocalDate startedOn);

    /** Lança ou corrige a colheita da safra em andamento; sem área, vale o talhão todo. */
    SeasonView recordHarvest(Long cycleId, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            String userId);

    /** Devolve a colheita exatamente ao que era antes de um lançamento, inclusive "sem colheita" (o Desfazer). */
    SeasonView restoreHarvest(Long cycleId, BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            String userId);
}
