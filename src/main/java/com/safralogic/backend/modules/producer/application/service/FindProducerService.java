package com.safralogic.backend.modules.producer.application.service;

import java.util.List;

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
     * Busca um produtor pelo ID. Lança exceção se não encontrado.
     *
     * @param id ID do produtor
     * @return produtor encontrado
     * @throws ProducerNotFoundException se o produtor não existir ou estiver
     *                                   inativo
     */
    public List<Producer> executeAll(String userId) {
        log.info("Listando todos os produtores: userId={}", userId);
        return findPort.findByUserId(userId);
    }

    public Producer execute(Long id, String userId) {
        log.info("Buscando produtor: id={}, userId={}", id, userId);

        Producer producer = findPort.findById(id, userId)
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", id));

        log.info("Produtor encontrado: id={}", id);
        return producer;
    }
}
