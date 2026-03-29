package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;

public interface SoilAnalysisRepository extends JpaRepository<SoilAnalysisJpaEntity, Long> {

    Page<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId, Pageable pageable);

    List<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId);
}
