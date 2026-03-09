package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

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
    private final FarmModuleFacade farmModuleFacade;

    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de talhao: id={}, userId={}", id, userId);

        Field field = findPort.findById(id)
                .orElseThrow(
                        () -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id));

        // Valida se a fazenda está ativa, caso contrário não faria sentido inativar
        // algo que já estaria inativado em cascata lógica.
        farmModuleFacade.findFarmById(field.getFarmId(), userId);

        field.deactivate();
        savePort.save(field);

        log.info("Talhao desativado com sucesso: id={}", id);
    }
}
