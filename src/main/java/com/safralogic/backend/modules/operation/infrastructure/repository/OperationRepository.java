package com.safralogic.backend.modules.operation.infrastructure.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

public interface OperationRepository extends JpaRepository<OperationJpaEntity, Long> {

    Page<OperationJpaEntity> findByFieldId(Long fieldId, Pageable pageable);

    List<OperationJpaEntity> findByFieldId(Long fieldId);
}
