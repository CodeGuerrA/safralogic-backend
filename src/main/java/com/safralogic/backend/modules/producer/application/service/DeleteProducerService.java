package com.safralogic.backend.modules.producer.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela exclusão (soft delete) de um produtor.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteProducerService {

    private final ProducerFindPort findPort;
    private final ProducerSavePort savePort;

    /**
     * Realiza o soft delete de um produtor: busca, desativa e salva.
     *
     * @param id ID do produtor a ser desativado
     * @throws ProducerNotFoundException se o produtor não existir ou estiver
     *                                   inativo
     */
    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de produtor: id={}, userId={}", id, userId);

        Producer producer = findPort.findById(id, userId)
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", id));

        producer.deactivate();
        savePort.save(producer);

        log.info("Produtor desativado com sucesso: id={}", id);
    }
}
