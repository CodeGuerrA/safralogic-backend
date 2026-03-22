package com.safralogic.backend.modules.operation.infrastructure.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

public interface OperationRepository extends JpaRepository<OperationJpaEntity, Long> {

    // Lista operações ativas de um talhão com paginação
    Page<OperationJpaEntity> findByFieldId(Long fieldId, Pageable pageable);
    
    // Lista TODAS as operações ativas de todos os talhões e fazendas de um produtor
    @Query(value = "SELECT op FROM OperationJpaEntity op WHERE op.field.farm.userId = :userId",
           countQuery = "SELECT COUNT(op) FROM OperationJpaEntity op WHERE op.field.farm.userId = :userId")
    Page<OperationJpaEntity> findAllByUserId(@Param("userId") String userId, Pageable pageable);

    // Lista todas as operações ativas de um talhão (sem paginação — usado na cascata de soft delete)
    List<OperationJpaEntity> findByFieldId(Long fieldId);

    @Query("SELECT op FROM OperationJpaEntity op WHERE op.cycleId = :cycleId ORDER BY op.date DESC")
    Page<OperationJpaEntity> findByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);
}
