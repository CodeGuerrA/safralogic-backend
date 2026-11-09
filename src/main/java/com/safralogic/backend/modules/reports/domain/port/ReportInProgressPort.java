package com.safralogic.backend.modules.reports.domain.port;

/** Quantos relatórios do dono ainda estão em geração: o teto por pessoa na fila compartilhada. */
public interface ReportInProgressPort {

    long countGeneratingByOwner(String generatedBy);
}
