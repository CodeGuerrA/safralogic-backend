package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;

public interface SoilAnalysisLayerRepository extends JpaRepository<SoilAnalysisLayerJpaEntity, Long> {

    /** Todas as camadas de uma análise em uma consulta só — sem N+1. */
    List<SoilAnalysisLayerJpaEntity> findAllBySoilAnalysisId(Long soilAnalysisId);

    void deleteAllBySoilAnalysisId(Long soilAnalysisId);
}
