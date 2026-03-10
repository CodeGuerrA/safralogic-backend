package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pelo soft delete de um talhão.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteFieldService {

    private final FieldFindPort findPort;
    private final FieldSavePort savePort;
    private final FarmFindPort farmFindPort;
    private final OperationModuleFacade operationModuleFacade;

    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de talhao: id={}, userId={}", id, userId);

        Field field = findPort.findById(id)
                .orElseThrow(
                        () -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id));

        // Valida se a fazenda está ativa, caso contrário não faria sentido inativar
        // algo que já estaria inativado em cascata lógica.
        farmFindPort.findById(field.getFarmId(), userId)
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        field.getFarmId()));

        field.deactivate();
        savePort.save(field);

        // Cascata lógica de soft delete para módulos inferiores (Módulo de Operações)
        log.info("Disparando desativacao em cascata para operacoes do talhao: id={}", id);
        operationModuleFacade.deactivateOperationsByFieldId(field.getId(), userId);

        log.info("Talhao desativado com sucesso (incluindo operacoes vinculadas): id={}", id);
    }
}
