package com.safralogic.backend.modules.inventory.infrastructure.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.OperationInputJpaEntity;

public interface OperationInputRepository extends JpaRepository<OperationInputJpaEntity, Long> {

    List<OperationInputJpaEntity> findByOperationIdOrderByIdAsc(Long operationId);

    /** Em lote e com flush antes: sem ele o Hibernate grava as linhas novas antes de apagar e esbarra na unicidade. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM OperationInputJpaEntity i WHERE i.operationId = :operationId")
    void deleteByOperationId(@Param("operationId") Long operationId);

    boolean existsByItemIdAndOutputMovementIdIsNull(Long itemId);
}
