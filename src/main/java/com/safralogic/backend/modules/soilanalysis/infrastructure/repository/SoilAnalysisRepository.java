package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;

public interface SoilAnalysisRepository extends JpaRepository<SoilAnalysisJpaEntity, Long> {

    /** A chave do PDF no MinIO; findFirst porque a coluna não tem UNIQUE. */
    Optional<SoilAnalysisJpaEntity> findFirstByObjectKey(String objectKey);

    Page<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId, Pageable pageable);

    List<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId);
}
