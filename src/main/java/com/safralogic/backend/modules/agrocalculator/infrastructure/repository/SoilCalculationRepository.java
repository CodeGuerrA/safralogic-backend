package com.safralogic.backend.modules.agrocalculator.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;

public interface SoilCalculationRepository extends JpaRepository<SoilCalculationJpaEntity, Long> {

    Page<SoilCalculationJpaEntity> findAllByFieldIdOrderByCreatedAtDesc(Long fieldId, Pageable pageable);
}
