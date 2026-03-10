package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.dto.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por atualizar os dados de um talhão existente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateFieldService {

    private final FieldUpdatePort updatePort;
    private final FieldFindPort findPort;
    private final FarmFindPort farmFindPort;

    public Field execute(UpdateFieldDomainRequest request) {
        log.info("Iniciando atualizacao de talhao: id={}, userId={}", request.id(), request.userId());

        Field field = findPort.findById(request.id())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado",
                        request.id()));

        // Valida se a fazenda relacionada ainda está ativa
        farmFindPort.findById(field.getFarmId(), request.userId())
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        field.getFarmId()));

        field.setIdentification(request.identification());
        field.setArea(request.area());
        field.setCurrentCrop(request.currentCrop());
        field.setSoilType(request.soilType());

        Field updatedField = updatePort.update(field);

        log.info("Talhao atualizado com sucesso: id={}", updatedField.getId());
        return updatedField;
    }
}
