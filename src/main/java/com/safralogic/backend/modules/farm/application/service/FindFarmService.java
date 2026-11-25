package com.safralogic.backend.modules.farm.application.service;

import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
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
     * Busca uma fazenda pelo ID, sem a quantidade de talhões: serve a quem só confere dono ou lê os dados.
     * Retorna a fazenda apenas se ela e seu produtor estiverem ativos.
     *
     * @param id ID da fazenda
     * @return fazenda encontrada
     * @throws FarmNotFoundException     se a fazenda não existir ou estiver inativa
     * @throws ProducerNotFoundException se o produtor associado estiver inativo
     */
    public Farm execute(Long id, String userId) {
        return find(id, userId, () -> findPort.findById(id, userId));
    }

    /** Como {@link #execute}, com a quantidade de talhões: só para a resposta que a devolve. */
    public Farm executeWithFieldCount(Long id, String userId) {
        return find(id, userId, () -> findPort.findByIdWithFieldCount(id, userId));
    }

    private Farm find(Long id, String userId, Supplier<Optional<Farm>> lookup) {
        log.debug("Buscando fazenda por id={}, userId={}", id, userId);

        Farm farm = lookup.get()
                .orElseThrow(
                        () -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", id));

        producerFindPort.findById(farm.getProducerId(), userId)
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", farm.getProducerId()));

        log.debug("Fazenda encontrada: id={}", id);
        return farm;
    }
}
