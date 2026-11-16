package com.safralogic.backend.modules.cycle.application.facade;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/**
 * Entrada do módulo de ciclos. Toda operação recebe o usuário e confere a posse
 * do talhão (SEC-02): não há busca de ciclo sem dono.
 */
public interface CycleModuleFacade {

    Cycle createCycle(CreateCycleDomainRequest request, String userId);

    Cycle completeCycle(CompleteCycleDomainRequest request, String userId);

    List<Cycle> listCyclesByField(Long fieldId, String userId);
    Cycle findById(Long cycleId, String userId);

    /**
     * Confere que a safra é do usuário (404 se não for) e que está em andamento (422 se encerrada). Para quem vai
     * criar, alterar, excluir, finalizar ou reabrir algo que pertence à safra.
     */
    Cycle requireWritable(Long cycleId, String userId);

    /** Lança ou corrige a colheita da safra em andamento; na encerrada, 422 (safra só leitura). */
    Cycle recordHarvest(RecordHarvestDomainRequest request, String userId);

    /** Informa, corrige ou apaga (nulo) o preço esperado da saca; só na safra em andamento. */
    Cycle changeExpectedSalePrice(Long cycleId, BigDecimal price, String userId);

    /** Resultado econômico da safra (custo, colheita e as contas da Embrapa). */
    CycleSeasonResult findResult(Long cycleId, String userId);

    /** Comparativo: o resultado de cada safra do talhão, da mais recente para a mais antiga. */
    List<CycleSeasonResult> listResultsByField(Long fieldId, String userId);
}
