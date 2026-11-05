package com.safralogic.backend.modules.agrocalculator.infrastructure.repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;

public interface SoilCalculationRepository extends JpaRepository<SoilCalculationJpaEntity, Long> {

    /** Sempre restrita a quem gravou: o UUID sozinho nunca localiza o cálculo de outra pessoa. */
    Optional<SoilCalculationJpaEntity> findByCreatedByAndClientRequestId(String createdBy,
            UUID clientRequestId);

    Page<SoilCalculationJpaEntity> findAllByFieldIdOrderByCreatedAtDesc(Long fieldId, Pageable pageable);

    // O id desempata cálculos gravados no mesmo instante.
    List<SoilCalculationJpaEntity> findAllByFieldIdOrderByCreatedAtDescIdDesc(Long fieldId);

    /** Ids dos cálculos automáticos de um laudo: a lápide do sincronizador sai antes do delete em lote. */
    @Query("SELECT c.id FROM SoilCalculationJpaEntity c WHERE c.soilAnalysisId = :soilAnalysisId AND c.generatedAutomatically = true")
    List<Long> findGeneratedAutomaticallyIds(@Param("soilAnalysisId") Long soilAnalysisId);

    @Modifying
    @Transactional
    long deleteBySoilAnalysisIdAndGeneratedAutomaticallyTrue(Long soilAnalysisId);
}
