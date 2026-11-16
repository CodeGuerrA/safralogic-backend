package com.safralogic.backend.modules.inventory.infrastructure.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.InventoryItemJpaEntity;

import jakarta.persistence.LockModeType;

public interface InventoryItemRepository
        extends JpaRepository<InventoryItemJpaEntity, Long>, JpaSpecificationExecutor<InventoryItemJpaEntity> {

    Optional<InventoryItemJpaEntity> findByIdAndUserId(Long id, String userId);

    /** SELECT ... FOR UPDATE: segura a linha até o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventoryItemJpaEntity i WHERE i.id = :id AND i.userId = :userId")
    Optional<InventoryItemJpaEntity> lockByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    @Query("""
            SELECT COUNT(i) > 0 FROM InventoryItemJpaEntity i
            WHERE i.farmId = :farmId AND LOWER(i.name) = LOWER(:name) AND i.id <> :exceptId
            """)
    boolean existsByFarmAndName(@Param("farmId") Long farmId, @Param("name") String name,
            @Param("exceptId") Long exceptId);
}
