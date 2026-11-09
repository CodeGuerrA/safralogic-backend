package com.safralogic.backend.modules.reports.domain.port;

import java.time.LocalDateTime;

public interface InterruptedReportPort {

    /**
     * Marca FAILED (INTERRUPTED) o que segue em GENERATING desde antes do corte: o pedido ficou só na
     * memória de um servidor que parou. Devolve quantos foram marcados.
     */
    int failGeneratingCreatedBefore(LocalDateTime cutoff);
}
