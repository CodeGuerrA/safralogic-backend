package com.safralogic.backend.modules.operation.infrastructure.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

public interface OperationRepository extends JpaRepository<OperationJpaEntity, Long> {

    // Lista operações ativas de um talhão com paginação
    Page<OperationJpaEntity> findByFieldId(Long fieldId, Pageable pageable);

    // Lista todas as operações ativas de um talhão (sem paginação — usado na cascata de soft delete)
    List<OperationJpaEntity> findByFieldId(Long fieldId);
}
