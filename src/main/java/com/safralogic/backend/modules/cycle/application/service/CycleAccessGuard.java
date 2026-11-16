package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * Posse do ciclo (SEC-02): o ciclo não guarda dono, é de quem é dono do talhão
 * dele. Um lugar só para a regra, usado por todas as entradas do módulo. A
 * checagem do talhão é a do FieldModuleFacade: outro usuário recebe "não
 * encontrado", sem saber que o ciclo existe.
 */
@Component
@RequiredArgsConstructor
public class CycleAccessGuard {

    private final FindCycleByIdService findCycleByIdService;
    private final FieldModuleFacade fieldModuleFacade;

    public Cycle requireOwned(Long cycleId, String userId) {
        return requireOwnedWithField(cycleId, userId).cycle();
    }

    /** A mesma conferência, devolvendo também o talhão (a área dele entra na colheita e no resultado). */
    public OwnedCycle requireOwnedWithField(Long cycleId, String userId) {
        Cycle cycle = findCycleByIdService.execute(cycleId);
        return new OwnedCycle(cycle, requireOwnedField(cycle.getFieldId(), userId));
    }

    public Field requireOwnedField(Long fieldId, String userId) {
        return fieldModuleFacade.findFieldById(fieldId, userId);
    }
}
