package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * Posse do ciclo (SEC-02): o ciclo não guarda dono, é de quem é dono do talhão
 * dele. Um lugar só para a regra, usado por todas as entradas do módulo. A
 * checagem do talhão é a do FieldModuleFacade: outro usuário recebe "não
 * encontrado", sem saber que o ciclo existe: a safra de outro dono e a safra que não existe
 * respondem igual (mesma exceção, chave, status e texto).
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
        try {
            return new OwnedCycle(cycle, requireOwnedField(cycle.getFieldId(), userId));
        } catch (FieldNotFoundException notTheOwner) {
            // Sem a causa: a mesma resposta de "a safra não existe", para o id não revelar que existe em outra conta.
            throw new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado: id=" + cycleId,
                    cycleId);
        }
    }

    /**
     * Safra encerrada é só leitura: 422 (CYCLE_READ_ONLY), o mesmo status de OPERATION_CYCLE_COMPLETED. É a única
     * fábrica desse erro. A posse se confere antes (requireOwnedWritable), para a recusa não revelar a safra de
     * outro dono.
     */
    public Cycle requireWritable(Cycle cycle) {
        if (cycle.isCompleted()) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_ONLY,
                    "Safra encerrada: só leitura. cycleId=" + cycle.getId());
        }
        return cycle;
    }

    /** Dono primeiro (404 para a safra de outro usuário), depois a situação da safra (422 se encerrada). */
    public Cycle requireOwnedWritable(Long cycleId, String userId) {
        return requireWritable(requireOwned(cycleId, userId));
    }

    public Field requireOwnedField(Long fieldId, String userId) {
        return fieldModuleFacade.findFieldById(fieldId, userId);
    }
}
