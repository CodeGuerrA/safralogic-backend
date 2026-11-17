package com.safralogic.backend.modules.zarc.domain.enums;

/**
 * Por que a janela veio ou não veio. Código estável para a tela decidir sem ler texto. Só AVAILABLE traz decêndios.
 */
public enum PlantingWindowStatus {
    /** Há janela para a cultura, o município e o solo. */
    AVAILABLE,
    /** A tabela do ZARC ainda não foi carregada neste ambiente (importação desligada ou sem rodar). */
    SOURCE_NOT_LOADED,
    /** O talhão não tem cultura informada. */
    CROP_NOT_SET,
    /** A cultura do talhão não tem zoneamento no sistema. */
    CROP_NOT_ZONED,
    /** A fazenda não tem cidade, ou o município não consta na tábua. */
    MUNICIPALITY_NOT_FOUND,
    /** Faltam argila, silte e areia do laudo (ou eles não fecham 100%) para saber o grupo de solo. */
    SOIL_DATA_MISSING,
    /**
     * O laudo tem a granulometria, mas o solo é arenoso demais para ter tipo ou classe no ZARC (argila abaixo de
     * 10% ou água disponível abaixo de 0,34 mm/cm): a IN SPA/MAPA nº 2/2021 e a nº 1/2022 começam acima disso.
     * Escolher outro grupo na tela não resolve; não há janela para esse solo.
     */
    SOIL_NOT_ZONABLE,
    /** O ZARC não indica plantio nenhum para essa cultura neste município e solo. */
    NO_WINDOW,
    /**
     * Só na avaliação de uma data: a janela existe, mas não tem o grupo de ciclo da cultivar pedido. A janela do
     * talhão nunca devolve este estado.
     */
    CYCLE_NOT_IN_WINDOW
}
