package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

import lombok.RequiredArgsConstructor;

/**
 * Posse nas entradas de operação que recebem talhão ou ciclo do cliente: a operação é de quem é
 * dono do talhão. A regra é a do FieldModuleFacade e a do CycleModuleFacade, como na visita
 * (SEC-02): outro usuário recebe "não encontrado", sem saber se o id existe.
 */
@Component
@RequiredArgsConstructor
public class OperationAccessGuard {

    private final FieldModuleFacade fieldModuleFacade;
    private final CycleModuleFacade cycleModuleFacade;

    public void requireOwnedField(Long fieldId, String userId) {
        fieldModuleFacade.findFieldById(fieldId, userId);
    }

    public void requireOwnedCycle(Long cycleId, String userId) {
        cycleModuleFacade.findById(cycleId, userId);
    }

    /**
     * Safra encerrada é só leitura: confere, depois da posse da operação, que a safra dela está em andamento
     * (422 se encerrada). Operação antiga, sem safra, não tem o que conferir.
     */
    public void requireWritableCycle(Long cycleId, String userId) {
        if (cycleId != null) {
            cycleModuleFacade.requireWritable(cycleId, userId);
        }
    }

    /** cycleId é opcional na escrita: sem ele, o ciclo sai do próprio talhão, já conferido. */
    public void requireOwnedTarget(Long fieldId, Long cycleId, String userId) {
        requireOwnedField(fieldId, userId);
        if (cycleId != null) {
            requireOwnedCycle(cycleId, userId);
        }
    }
}
