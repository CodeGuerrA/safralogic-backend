package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela atualização de dados de uma fazenda existente.
 * Valida que tanto a fazenda quanto o produtor associado estão ativos.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateFarmService {

    private final FarmFindPort findPort;
    private final FarmUpdatePort updatePort;
    private final ProducerFindPort producerFindPort;

    /**
     * Atualiza os dados de uma fazenda existente.
     *
     * @param request dados para atualização
     * @return fazenda atualizada
     * @throws FarmNotFoundException     se a fazenda não existir ou estiver inativa
     * @throws ProducerNotFoundException se o produtor associado estiver inativo
     */
    public Farm execute(UpdateFarmDomainRequest request) {
        log.info("Iniciando atualizacao de fazenda: id={}, userId={}", request.id(), request.userId());

        Farm farm = findPort.findById(request.id(), request.userId())
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        request.id()));

        producerFindPort.findById(farm.getProducerId(), request.userId())
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", farm.getProducerId()));

        farm.update(request.name(), request.city(), request.state());
        Farm updatedFarm = updatePort.update(farm);

        log.info("Fazenda atualizada com sucesso: id={}", updatedFarm.getId());
        return updatedFarm;
    }
}
