package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.time.Duration;
import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

/**
 * Métricas de qualidade da extração por laboratório e por modelo (EXT-10). É
 * observação: quem chama não deixa uma falha aqui derrubar a leitura do laudo.
 */
public interface ExtractionMetricsPort {

    /**
     * @param labName laboratório como o laudo imprime (lido pela IA); pode ser nulo
     * @param model modelo que leu o laudo
     * @param layerStatuses status de conferência de cada camada gravada
     */
    void recordSuccess(String labName, String model, List<ConsistencyStatus> layerStatuses, Duration duration);

    void recordFailure(String model, Duration duration);
}
