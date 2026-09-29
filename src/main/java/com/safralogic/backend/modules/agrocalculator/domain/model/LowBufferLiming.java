package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

/**
 * Calagem de solo pouco tamponado pelas equações do manual RS/SC (2016, item 5.2.1):
 * a necessidade vem da matéria orgânica e do Al trocável, para 0-20 cm e PRNT 100%, e
 * recebe os mesmos ajustes de PRNT e de aplicação que a dose da tabela SMP.
 *
 * @param organicMatterPercent MO usada na equação, %
 * @param aluminumCmolc Al usado na equação, em cmolc/dm3
 * @param requirementTons NC da equação (PRNT 100%, 0-20 cm); zero quando a conta dá negativa
 * @param referenceDosePerHectareTons NC corrigida pelo PRNT, antes do ajuste de aplicação
 * @param dosePerHectareTons quantidade a aplicar, depois da profundidade e da superfície
 * @param totalTons total para a área; nulo sem área
 */
public record LowBufferLiming(
        BigDecimal organicMatterPercent,
        BigDecimal aluminumCmolc,
        BigDecimal requirementTons,
        BigDecimal referenceDosePerHectareTons,
        BigDecimal dosePerHectareTons,
        BigDecimal totalTons) {
}
