package com.safralogic.backend.modules.soilanalysis.application.event;

/** Laudo recebido e gravado: a leitura automática pode começar. */
public record SoilAnalysisUploadedEvent(Long soilAnalysisId) {
}
