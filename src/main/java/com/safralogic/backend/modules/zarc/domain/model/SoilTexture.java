package com.safralogic.backend.modules.zarc.domain.model;

import java.math.BigDecimal;

/**
 * Granulometria do talhão, em %. Silte e areia são nulos quando o laudo não os traz; então só o sistema por argila
 * (tipos 1 a 3) dá para classificar.
 *
 * Duas profundidades, porque as duas normas do ZARC diferem: {@code clay}, {@code silt} e {@code sand} são da camada
 * de 0 a 40 cm (IN SPA/MAPA nº 1/2022, classes AD); {@code clayTo50cm} é a argila de 0 a 50 cm (IN SPA/MAPA nº 2/2021,
 * tipos 1 a 3). Fonte da diferença: Comunicado do MAPA de 22/05/2023, página 2.
 */
public record SoilTexture(BigDecimal clay, BigDecimal silt, BigDecimal sand, BigDecimal clayTo50cm) {

    /** Laudo sem separar profundidades: a mesma argila serve aos dois sistemas. */
    public SoilTexture(BigDecimal clay, BigDecimal silt, BigDecimal sand) {
        this(clay, silt, sand, clay);
    }

    public boolean hasAllFractions() {
        return clay != null && silt != null && sand != null;
    }

    /** A argila do sistema por tipos: a de 0 a 50 cm, ou a de 0 a 40 cm quando só ela existe. */
    public BigDecimal clayForTypes() {
        return clayTo50cm != null ? clayTo50cm : clay;
    }
}
