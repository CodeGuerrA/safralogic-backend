package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleIdSearchPort;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de safra para quem lê de fora do módulo (hoje, o assistente). Só lê: a gravação fica na
 * {@link CycleModuleFacade}. Cada cliente recebe só o papel que usa ({@link ActiveCycleLookup}, {@link CycleIdSearch}). Confere o dono do talhão e chama a porta de papel da safra ativa; a busca por nome já filtra o dono na consulta.
 */
@Component
@RequiredArgsConstructor
public class CycleQueryFacade implements ActiveCycleLookup, CycleIdSearch {

    private final ActiveCycleFindPort activeCycleFindPort;
    private final CycleAccessGuard guard;
    private final CycleIdSearchPort cycleIdSearchPort;

    @Override
    public Optional<Cycle> findActiveCycle(Long fieldId, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return activeCycleFindPort.findActiveByFieldId(fieldId);
    }

    @Override
    public List<Long> findOwnedIdsByName(String userId, String term) {
        return cycleIdSearchPort.findIdsByOwnerAndName(userId, term);
    }
}
