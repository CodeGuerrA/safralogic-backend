package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSummary;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleIdSearchPort;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de safra para quem lê de fora do módulo (o assistente e o ZARC). Só lê: a gravação fica na
 * {@link CycleModuleFacade}. Cada cliente recebe só o papel que usa; quem confere o dono é o guarda do módulo, e a
 * busca por nome já filtra o dono na consulta.
 */
@Component
@RequiredArgsConstructor
public class CycleQueryFacade implements ActiveCycleLookup, CycleIdSearch, OwnedCycleReader, WritableCycleReader,
        FieldActiveCycleReader, FieldCyclesLister, SeasonReader {

    private final ActiveCycleFindPort activeCycleFindPort;
    private final CycleAccessGuard guard;
    private final CycleIdSearchPort cycleIdSearchPort;
    private final ListCyclesService listCyclesService;

    @Override
    public Optional<Cycle> findActiveCycle(Long fieldId, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return activeCycleFindPort.findActiveByFieldId(fieldId);
    }

    @Override
    public List<Long> findOwnedIdsByName(String userId, String term) {
        return cycleIdSearchPort.findIdsByOwnerAndName(userId, term);
    }

    @Override
    public Optional<CycleRef> findActiveCycleOf(Long ownedFieldId) {
        return activeCycleFindPort.findActiveByFieldId(ownedFieldId).map(CycleQueryFacade::toRef);
    }

    @Override
    public List<CycleSummary> listCyclesByField(Long fieldId, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return listCyclesService.execute(fieldId).stream()
                .map(cycle -> new CycleSummary(cycle.getId(), cycle.getStartDate()))
                .toList();
    }

    @Override
    public CycleRef findOwnedCycle(Long cycleId, String userId) {
        return toRef(guard.requireOwned(cycleId, userId));
    }

    @Override
    public CycleRef requireWritableCycle(Long cycleId, String userId) {
        return toRef(guard.requireOwnedWritable(cycleId, userId));
    }

    @Override
    public Optional<SeasonView> findActiveSeason(Long fieldId, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return activeCycleFindPort.findActiveByFieldId(fieldId).map(SeasonView::of);
    }

    @Override
    public SeasonView findSeason(Long cycleId, String userId) {
        return SeasonView.of(guard.requireOwned(cycleId, userId));
    }

    private static CycleRef toRef(Cycle cycle) {
        return new CycleRef(cycle.getId(), cycle.getFieldId());
    }
}
