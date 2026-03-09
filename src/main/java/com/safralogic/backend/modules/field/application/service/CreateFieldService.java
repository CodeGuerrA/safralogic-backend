package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por criar um novo talhão associado a uma fazenda.
 * Valida a existência da fazenda associada.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateFieldService {

    private final FieldSavePort savePort;
    private final FarmModuleFacade farmFacade;

    public Field execute(CreateFieldDomainRequest request) {
        log.info("Iniciando criacao de talhao: farmId={}, userId={}", request.farmId(), request.userId());

        // Valida se a fazenda existe e está ativa
        farmFacade.findFarmById(request.farmId(), request.userId());

        Field newField = Field.builder()
                .farmId(request.farmId())
                .identification(request.identification())
                .area(request.area())
                .currentCrop(request.currentCrop())
                .soilType(request.soilType())
                .active(true)
                .build();

        Field savedField = savePort.save(newField);

        log.info("Talhao criado com sucesso: id={}, farmId={}", savedField.getId(), savedField.getFarmId());
        return savedField;
    }
}
