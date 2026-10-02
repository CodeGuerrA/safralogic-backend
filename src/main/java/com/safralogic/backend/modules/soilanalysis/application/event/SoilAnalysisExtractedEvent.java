package com.safralogic.backend.modules.soilanalysis.application.event;

/**
 * Laudo lido e camadas gravadas: o diagnóstico automático do talhão pode rodar (INT-02).
 * Leva o dono do pedido para o diagnóstico conferir a posse como qualquer requisição,
 * sem leitura "de sistema" que pule a checagem.
 */
public record SoilAnalysisExtractedEvent(Long soilAnalysisId, String userId) {
}
