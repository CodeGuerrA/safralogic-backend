package com.safralogic.backend.modules.producer.application.service;

import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela busca de um produtor por ID.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindProducerService {

    private final ProducerFindPort findPort;

    /**
     * Busca um produtor pelo ID, sem a quantidade de fazendas: serve a quem só confere dono ou lê os dados.
     * Lança exceção se não encontrado.
     *
     * @param id ID do produtor
     * @return produtor encontrado
     * @throws ProducerNotFoundException se o produtor não existir ou estiver
     *                                   inativo
     */
    public Producer execute(Long id, String userId) {
        return find(id, userId, () -> findPort.findById(id, userId));
    }

    /** Como {@link #execute}, com a quantidade de fazendas: só para a resposta que a devolve. */
    public Producer executeWithFarmCount(Long id, String userId) {
        return find(id, userId, () -> findPort.findByIdWithFarmCount(id, userId));
    }

    private Producer find(Long id, String userId, Supplier<Optional<Producer>> lookup) {
        log.info("Buscando produtor: id={}, userId={}", id, userId);

        Producer producer = lookup.get()
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", id));

        log.info("Produtor encontrado: id={}", id);
        return producer;
    }
}
