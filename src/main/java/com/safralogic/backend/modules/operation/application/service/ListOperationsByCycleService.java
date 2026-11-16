package com.safralogic.backend.modules.operation.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationByCycleListPort;
import com.safralogic.backend.modules.operation.domain.port.OperationWithoutCostListPort;
import com.safralogic.backend.modules.operation.domain.port.StockCostCoveragePort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListOperationsByCycleService {

    private final OperationByCycleListPort cycleListPort;
    private final OperationWithoutCostListPort withoutCostListPort;
    private final StockCostCoveragePort stockCostCoverage;

    public Page<Operation> execute(Long cycleId, Pageable pageable) {
        log.debug("Listando operações por ciclo: cycleId={}", cycleId);
        return SpringPages.toPage(
                cycleListPort.listByCycleId(cycleId, SpringPages.toQuery(pageable)), pageable);
    }

    /**
     * As do ciclo que ainda não têm custo, da mais recente à mais antiga. Quem gastou insumo do estoque já tem custo
     * pela baixa, então fica fora: é a mesma conta do "sem custo" do resultado da safra.
     */
    public Page<Operation> executeWithoutCost(Long cycleId, Pageable pageable) {
        log.debug("Listando operações sem custo do ciclo: cycleId={}", cycleId);
        return SpringPages.toPage(
                withoutCostListPort.listWithoutCostByCycleId(cycleId, stockCostCoverage.operationIdsWithStockCost(cycleId),
                        SpringPages.toQuery(pageable)),
                pageable);
    }
}
