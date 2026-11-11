package com.safralogic.backend.modules.soilanalysis.domain.port;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

public interface SoilAnalysisSavePort {

    SoilAnalysis save(SoilAnalysis soilAnalysis);

    /**
     * Marca o laudo como em leitura (PENDING) só se ele ainda não estiver, numa operação atômica no banco.
     * Devolve false quando outra leitura já o marcou (ou o laudo não existe): quem perde não dispara a leitura.
     */
    boolean claimForExtraction(Long soilAnalysisId);
}
