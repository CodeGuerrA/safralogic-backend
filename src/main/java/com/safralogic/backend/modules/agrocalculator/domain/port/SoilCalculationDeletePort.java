package com.safralogic.backend.modules.agrocalculator.domain.port;

public interface SoilCalculationDeletePort {

    void delete(Long id);

    /** Apaga os cálculos automáticos de um laudo, antes de o diagnóstico gerar de novo. */
    void deleteGeneratedAutomatically(Long soilAnalysisId);
}
