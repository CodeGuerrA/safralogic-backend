package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;

public interface SoilAnalysisLayerRepository extends JpaRepository<SoilAnalysisLayerJpaEntity, Long> {

    /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PATCH passar no meio. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM SoilAnalysisLayerJpaEntity l WHERE l.id = :id")
    Optional<SoilAnalysisLayerJpaEntity> lockById(@Param("id") Long id);

    /** Todas as camadas de uma análise em uma consulta só — sem N+1. */
    List<SoilAnalysisLayerJpaEntity> findAllBySoilAnalysisId(Long soilAnalysisId);

    void deleteAllBySoilAnalysisId(Long soilAnalysisId);
}
