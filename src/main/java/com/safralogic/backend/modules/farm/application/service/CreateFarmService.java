package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela criação de uma nova fazenda associada a um produtor.
 * Valida que o produtor existe e está ativo antes de persistir a fazenda.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateFarmService {

    private final FarmSavePort savePort;
    private final ProducerFindPort producerFindPort;

    /**
     * Cria uma nova fazenda e persiste no banco de dados.
     * Lança ProducerNotFoundException se o produtor não existir ou estiver inativo.
     *
     * @param request dados para criação
     * @return fazenda criada e persistida
     */
    public Farm execute(CreateFarmDomainRequest request) {
        log.info("Iniciando criacao de fazenda: producerId={}, userId={}", request.producerId(), request.userId());

        producerFindPort.findById(request.producerId(), request.userId())
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", request.producerId()));

        Farm farm = Farm.builder()
                .name(request.name())
                .city(request.city())
                .state(request.state())
                .producerId(request.producerId())
                .userId(request.userId())
                .build();

        Farm savedFarm = savePort.save(farm);

        log.info("Fazenda criada com sucesso: id={}, producerId={}", savedFarm.getId(), savedFarm.getProducerId());
        return savedFarm;
    }
}
