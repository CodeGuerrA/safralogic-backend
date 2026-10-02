package com.safralogic.backend.modules.soilanalysis.application.event;

/** Laudo recebido e gravado: a leitura automática pode começar, em nome de quem enviou. */
public record SoilAnalysisUploadedEvent(Long soilAnalysisId, String userId) {
}
