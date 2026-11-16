package com.safralogic.backend.modules.cycle.application.facade;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de safra para quem lê de fora do módulo (hoje, o assistente). Só lê: a gravação fica na
 * {@link CycleModuleFacade}. Cada cliente recebe só o papel {@link ActiveCycleLookup}. Confere o dono do talhão e chama a porta de papel da safra ativa.
 */
@Component
@RequiredArgsConstructor
public class CycleQueryFacade implements ActiveCycleLookup {

    private final ActiveCycleFindPort activeCycleFindPort;
    private final CycleAccessGuard guard;

    @Override
    public Optional<Cycle> findActiveCycle(Long fieldId, String userId) {
        guard.requireOwnedField(fieldId, userId);
        return activeCycleFindPort.findActiveByFieldId(fieldId);
    }
}
