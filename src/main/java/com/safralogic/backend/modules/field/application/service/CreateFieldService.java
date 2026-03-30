package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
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
    private final FarmFindPort farmFindPort;

    public Field execute(CreateFieldDomainRequest request) {
        log.info("Iniciando criacao de talhao: farmId={}, userId={}", request.farmId(), request.userId());

        // Valida se a fazenda existe e está ativa
        farmFindPort.findById(request.farmId(), request.userId())
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        request.farmId()));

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
