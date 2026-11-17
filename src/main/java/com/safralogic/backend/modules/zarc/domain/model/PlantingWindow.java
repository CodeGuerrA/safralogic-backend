package com.safralogic.backend.modules.zarc.domain.model;

import java.util.List;

/**
 * A janela de plantio de uma cultura, num município, para um grupo de solo, um ciclo, um manejo e um nível de manejo,
 * como a Portaria do ZARC a indica. {@code risks} tem sempre 36 posições, uma por decêndio (índice 0 é o dec1).
 *
 * {@code managementLevel} é o NM1 a NM4 (Cod_NM, ZarcNM, IN SPA/MAPA nº 2/2025); nulo nas culturas e manejos em que a
 * tábua não tem nível. Numa mesma chave (município, ciclo, solo) a soja tem 4 linhas, uma por NM, com janelas
 * diferentes: nunca se misturam.
 */
public record PlantingWindow(
        String safra,
        ZarcCrop crop,
        long ibgeCode,
        SoilGroup soilGroup,
        int cycleCode,
        String ordinance,
        List<RiskLevel> risks,
        PlantingManagement management,
        Integer managementLevel) {

    public PlantingWindow {
        if (risks.size() != Decendio.COUNT) {
            throw new IllegalArgumentException("A janela do ZARC tem " + Decendio.COUNT + " decêndios");
        }
        if (managementLevel != null && (managementLevel < 1 || managementLevel > 4)) {
            throw new IllegalArgumentException("Nível de manejo do ZARC fora de 1 a 4: " + managementLevel);
        }
        risks = List.copyOf(risks);
    }

    /** Sequeiro sem nível de manejo: a forma da maioria das linhas da tábua. */
    public PlantingWindow(String safra, ZarcCrop crop, long ibgeCode, SoilGroup soilGroup, int cycleCode,
            String ordinance, List<RiskLevel> risks) {
        this(safra, crop, ibgeCode, soilGroup, cycleCode, ordinance, risks, PlantingManagement.SEQUEIRO, null);
    }

    public RiskLevel riskAt(int decendio) {
        return risks.get(decendio - 1);
    }
}
