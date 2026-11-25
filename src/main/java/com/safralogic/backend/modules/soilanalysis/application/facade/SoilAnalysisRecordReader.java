package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

/**
 * Papel de quem só lê os laudos de um talhão e as camadas deles como entidade completa (hoje, a escolha do laudo
 * para os cálculos do assistente). Os dois métodos recebem o usuário do token e conferem a posse antes de carregar
 * (SEC-01); a facade do módulo a estende. A {@link SoilReportReader} é o papel de quem lê só o resumo.
 */
public interface SoilAnalysisRecordReader {

    Page<SoilAnalysis> listByField(Long fieldId, Pageable pageable, String userId);

    List<SoilAnalysisLayer> listLayers(Long id, String userId);
}
