package com.safralogic.backend.modules.operation.infrastructure.adapter;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
import com.safralogic.backend.modules.operation.domain.port.OperationCostPort;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;

import lombok.RequiredArgsConstructor;

/** Soma os custos numa consulta só, agrupada por safra (sem uma ida ao banco por safra). */
@Component
@RequiredArgsConstructor
public class OperationCostQueryAdapter implements OperationCostPort {

    private final OperationRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<CycleCostSummary> summarizeByCycle(Collection<Long> cycleIds, Collection<Long> coveredOperationIds) {
        if (cycleIds == null || cycleIds.isEmpty()) {
            return List.of();
        }
        return repository.summarizeCostsByCycle(cycleIds,
                // IN () vazio não é portável: o id -1 nunca existe
                coveredOperationIds == null || coveredOperationIds.isEmpty() ? List.of(-1L) : coveredOperationIds);
    }
}
