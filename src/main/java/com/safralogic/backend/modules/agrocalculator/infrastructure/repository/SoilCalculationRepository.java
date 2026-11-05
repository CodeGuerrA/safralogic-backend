package com.safralogic.backend.modules.agrocalculator.infrastructure.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;

public interface SoilCalculationRepository extends JpaRepository<SoilCalculationJpaEntity, Long> {

    /** Sempre restrita a quem gravou: o UUID sozinho nunca localiza o cálculo de outra pessoa. */
    java.util.Optional<SoilCalculationJpaEntity> findByCreatedByAndClientRequestId(String createdBy,
            java.util.UUID clientRequestId);

    Page<SoilCalculationJpaEntity> findAllByFieldIdOrderByCreatedAtDesc(Long fieldId, Pageable pageable);

    // O id desempata cálculos gravados no mesmo instante.
    List<SoilCalculationJpaEntity> findAllByFieldIdOrderByCreatedAtDescIdDesc(Long fieldId);

    @Modifying
    @Transactional
    long deleteBySoilAnalysisIdAndGeneratedAutomaticallyTrue(Long soilAnalysisId);
}
