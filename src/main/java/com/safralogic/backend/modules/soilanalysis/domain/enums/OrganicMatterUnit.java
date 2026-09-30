package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Unidade em que o laudo imprime a matéria orgânica (EXT-07). O número é gravado como
 * impresso: % e g/dm³ são de volume (Boletim 100, item 3.2: 1 % = 10 g/dm³), g/kg e dag/kg
 * de massa, e passar de uma base para a outra exigiria supor a densidade (decisão do Carlos,
 * 30/09).
 */
public enum OrganicMatterUnit {
    G_DM3,
    PERCENT,
    G_KG,
    DAG_KG
}
