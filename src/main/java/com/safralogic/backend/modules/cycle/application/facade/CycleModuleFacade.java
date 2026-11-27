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
 * do talhão (SEC-02): não há busca de ciclo sem dono. Quem está fora do módulo recebe só o papel que usa
 * ({@link OwnedCycleFinder}, {@link WritableCycleFinder}, {@link CycleAccessChecker}, {@link FieldCyclesFinder},
 * {@link FieldSeasonResultReader} ou {@link CycleReader}); o controlador usa a fachada inteira.
 */
public interface CycleModuleFacade extends CycleReader, CycleAccessChecker, FieldSeasonResultReader, SeasonWriter {

    Cycle createCycle(CreateCycleDomainRequest request, String userId);

    Cycle completeCycle(CompleteCycleDomainRequest request, String userId);

    /** Lança ou corrige a colheita da safra em andamento; na encerrada, 422 (safra só leitura). */
    Cycle recordHarvest(RecordHarvestDomainRequest request, String userId);

    /** Informa, corrige ou apaga (nulo) o preço esperado da saca; só na safra em andamento. */
    Cycle changeExpectedSalePrice(Long cycleId, BigDecimal price, String userId);

    /** Comparativo: o resultado de cada safra do talhão, da mais recente para a mais antiga. */
    List<CycleSeasonResult> listResultsByField(Long fieldId, String userId);
}
