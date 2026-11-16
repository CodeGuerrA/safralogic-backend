package com.safralogic.backend.modules.inventory.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

import lombok.RequiredArgsConstructor;

/**
 * Posse do que vem de fora do módulo: a fazenda e a operação são do usuário ou "não encontradas", pela regra
 * dos facades dos próprios módulos (outro usuário não descobre se o id existe).
 */
@Component
@RequiredArgsConstructor
public class InventoryAccessGuard {

    private final FarmModuleFacade farmModuleFacade;
    private final FieldModuleFacade fieldModuleFacade;
    private final OperationModuleFacade operationModuleFacade;

    public void requireOwnedFarm(Long farmId, String userId) {
        farmModuleFacade.findFarmById(farmId, userId);
    }

    /** Ids das fazendas ativas do usuário: fazenda inativada some do estoque junto com o depósito dela. */
    public java.util.List<Long> activeFarmIds(String userId) {
        return farmModuleFacade.listFarms(null, userId, org.springframework.data.domain.Pageable.unpaged())
                .map(farm -> farm.getId()).getContent();
    }

    /** A operação do usuário, com a fazenda dela (o depósito de onde o insumo sai). */
    public OwnedOperation requireOwnedOperation(Long operationId, String userId) {
        Operation operation = operationModuleFacade.findOperationById(operationId, userId);
        Long farmId = fieldModuleFacade.findFieldById(operation.getFieldId(), userId).getFarmId();
        return new OwnedOperation(operation, farmId);
    }

    /** Como {@link #requireOwnedOperation}, travando a operação: para quem muda algo que depende do status dela. */
    public OwnedOperation requireOwnedOperationForUpdate(Long operationId, String userId) {
        Operation operation = operationModuleFacade.findOperationByIdForUpdate(operationId, userId);
        Long farmId = fieldModuleFacade.findFieldById(operation.getFieldId(), userId).getFarmId();
        return new OwnedOperation(operation, farmId);
    }

    public record OwnedOperation(Operation operation, Long farmId) {
    }
}
