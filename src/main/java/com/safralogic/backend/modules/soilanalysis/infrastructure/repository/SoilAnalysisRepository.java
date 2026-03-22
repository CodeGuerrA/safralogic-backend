package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;

public interface SoilAnalysisRepository extends JpaRepository<SoilAnalysisJpaEntity, Long> {

    Page<SoilAnalysisJpaEntity> findAllByFieldId(Long fieldId, Pageable pageable);
    Page<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId, Pageable pageable);
}
