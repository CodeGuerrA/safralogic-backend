package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.List;

/** O histórico recente de leituras de um laboratório, para o alerta da EXT-10. */
public interface ExtractionQualityPort {

    /**
     * Uma entrada por extração lida (EXTRACTED) do laboratório, da mais nova para a mais
     * antiga, true quando alguma camada ficou DIVERGENT ou OUT_OF_RANGE. Vazio sem nome.
     */
    List<Boolean> recentDivergence(String labName, int limit);
}
