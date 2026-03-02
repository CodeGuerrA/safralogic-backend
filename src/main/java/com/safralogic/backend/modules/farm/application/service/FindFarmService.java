package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela busca de uma fazenda por ID.
 * Valida que o produtor associado existe e está ativo antes de retornar a
 * fazenda.
 * Opção B: fazendas de produtores inativos ficam invisíveis automaticamente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindFarmService {

    private final FarmFindPort findPort;
    private final ProducerFindPort producerFindPort;

    /**
     * Busca uma fazenda pelo ID.
     * Retorna a fazenda apenas se ela e seu produtor estiverem ativos.
     *
     * @param id ID da fazenda
     * @return fazenda encontrada
     * @throws FarmNotFoundException     se a fazenda não existir ou estiver inativa
     * @throws ProducerNotFoundException se o produtor associado estiver inativo
     */
    public Farm execute(Long id) {
        log.debug("Buscando fazenda por id={}", id);

        Farm farm = findPort.findById(id)
                .orElseThrow(() -> new FarmNotFoundException(id));

        producerFindPort.findById(farm.getProducerId())
                .orElseThrow(() -> new ProducerNotFoundException(farm.getProducerId()));

        log.debug("Fazenda encontrada: id={}", id);
        return farm;
    }
}
