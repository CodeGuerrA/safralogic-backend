package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

/** Troca todas as camadas de um laudo pelas da leitura nova (a releitura é idempotente). */
public interface SoilAnalysisLayerReplacePort {

    /**
     * Apaga as camadas do laudo e grava as novas. Participa da transação de quem chama: a troca e a
     * atualização do laudo ficam ou inteiras ou nenhuma.
     */
    void replaceAll(Long soilAnalysisId, List<SoilAnalysisLayer> layers);
}
