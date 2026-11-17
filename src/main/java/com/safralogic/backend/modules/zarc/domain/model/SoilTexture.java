package com.safralogic.backend.modules.zarc.domain.model;

import java.math.BigDecimal;

/**
 * Granulometria do talhão, em %. Silte e areia são nulos quando o laudo não os traz; então só o sistema por argila
 * (tipos 1 a 3) dá para classificar.
 *
 * Duas profundidades, porque as duas normas do ZARC diferem: {@code clay}, {@code silt} e {@code sand} são da camada
 * de 0 a 40 cm (IN SPA/MAPA nº 1/2022, classes AD); {@code clayTo50cm} é a argila de 0 a 50 cm (IN SPA/MAPA nº 2/2021,
 * tipos 1 a 3). Fonte da diferença: Comunicado do MAPA de 22/05/2023, página 2.
 *
 * Cada sistema pode vir de um laudo diferente (a granulometria completa é feita uma vez; a química de rotina traz só a
 * argila): {@code availableWaterSource} é o laudo das três frações e {@code claySource} o da argila de 0 a 50 cm.
 * Nulos quando a textura não veio de laudo identificado.
 */
public record SoilTexture(BigDecimal clay, BigDecimal silt, BigDecimal sand, BigDecimal clayTo50cm,
        FieldPlantingWindow.ReportSource availableWaterSource, FieldPlantingWindow.ReportSource claySource) {

    /** Sem a origem dos dados: o valor é só o número, como nos testes e nas contas de classificação. */
    public SoilTexture(BigDecimal clay, BigDecimal silt, BigDecimal sand, BigDecimal clayTo50cm) {
        this(clay, silt, sand, clayTo50cm, null, null);
    }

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
