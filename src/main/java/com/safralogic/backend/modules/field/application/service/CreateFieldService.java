package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByCreatorRequestReader;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

import com.safralogic.backend.shared.sync.IdempotentCreation;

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
    private final FieldByCreatorRequestReader requestReader;

    public Field execute(CreateFieldDomainRequest request) {
        log.info("Iniciando criacao de talhao: farmId={}, userId={}", request.farmId(), request.userId());

        // Valida se a fazenda existe e está ativa
        farmFindPort.findById(request.farmId(), request.userId())
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        request.farmId()));

        // Com clientRequestId o reenvio devolve o talhão da primeira vez; em outra fazenda, 409.
        // Sem @Transactional de propósito (ver IdempotentCreation).
        Field savedField = IdempotentCreation.run(request.clientRequestId(),
                () -> requestReader.findByCreatorAndClientRequestId(request.userId(), request.clientRequestId()),
                existing -> existing.isFromFarm(request.farmId()),
                () -> savePort.save(Field.builder()
                        .farmId(request.farmId())
                        .identification(request.identification())
                        .area(request.area())
                        .currentCrop(request.currentCrop())
                        .soilType(request.soilType())
                        .active(true)
                        .createdBy(request.userId())
                        .clientRequestId(request.clientRequestId())
                        .build()))
                .value();

        log.info("Talhao criado com sucesso: id={}, farmId={}", savedField.getId(), savedField.getFarmId());
        return savedField;
    }
}
