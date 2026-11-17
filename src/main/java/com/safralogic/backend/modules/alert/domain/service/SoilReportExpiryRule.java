package com.safralogic.backend.modules.alert.domain.service;

import java.time.LocalDate;

/**
 * A regra de validade de um laudo de solo, como a aplicação a enxerga: a geração do aviso depende deste
 * contrato, não da classe que guarda o prazo configurado.
 */
public interface SoilReportExpiryRule {

    /** Se o laudo desta data já venceu em {@code today}. */
    boolean isExpired(LocalDate reportDate, LocalDate today);

    /** O prazo, em meses, que o aviso cita. */
    int maxAgeMonths();
}
