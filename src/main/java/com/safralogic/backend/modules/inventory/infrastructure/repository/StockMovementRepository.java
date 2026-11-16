package com.safralogic.backend.modules.inventory.infrastructure.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.StockMovementJpaEntity;

public interface StockMovementRepository extends JpaRepository<StockMovementJpaEntity, Long> {

    Page<StockMovementJpaEntity> findByItemId(Long itemId, Pageable pageable);

    /** Saída tem total negativo e estorno positivo: o custo do gasto é a soma com o sinal trocado. */
    @Query("""
            SELECT new com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost(m.cycleId, -SUM(m.totalCost))
            FROM StockMovementJpaEntity m
            WHERE m.cycleId IN :cycleIds AND m.type IN :types
            GROUP BY m.cycleId
            """)
    List<CycleInputCost> summarizeCostByCycle(@Param("cycleIds") Collection<Long> cycleIds,
            @Param("types") Collection<MovementType> types);

    /** Operação com saída líquida (a soma com sinal dos totais é negativa) gastou insumo. */
    @Query("""
            SELECT m.operationId
            FROM StockMovementJpaEntity m
            WHERE m.cycleId IN :cycleIds AND m.type IN :types AND m.operationId IS NOT NULL
            GROUP BY m.operationId
            HAVING SUM(m.totalCost) < 0
            """)
    List<Long> findOperationIdsWithCost(@Param("cycleIds") Collection<Long> cycleIds,
            @Param("types") Collection<MovementType> types);
}
