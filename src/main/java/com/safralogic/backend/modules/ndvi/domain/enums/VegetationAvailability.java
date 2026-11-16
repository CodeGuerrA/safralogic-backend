package com.safralogic.backend.modules.ndvi.domain.enums;

/** Situação da resposta. Qualquer coisa diferente de AVAILABLE nunca quer dizer "lavoura saudável". */
public enum VegetationAvailability {
    AVAILABLE,
    /** Função desligada pelo administrador. */
    DISABLED,
    /** O talhão ainda não tem ponto no mapa. */
    NO_LOCATION,
    /** O provedor falhou ou limitou as consultas. */
    UNAVAILABLE
}
