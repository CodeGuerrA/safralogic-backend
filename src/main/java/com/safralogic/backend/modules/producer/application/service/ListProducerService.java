package com.safralogic.backend.modules.producer.application.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela listagem paginada de produtores.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ListProducerService {

    private final ProducerListPort listPort;

    /**
     * Lista todos os produtores ativos com paginação.
     *
     * @param pageable parâmetros de paginação
     * @return página de produtores
     */
    public Page<Producer> execute(String userId, Pageable pageable) {
        log.info("Listando produtores para o userId={}: page={}, size={}", userId, pageable.getPageNumber(),
                pageable.getPageSize());

        Page<Producer> producers = listPort.findAll(userId, pageable);

        log.info("Produtores listados: total={}", producers.getTotalElements());
        return producers;
    }

    public List<Producer> executeAll(String userId) {
        log.info("Listando todos os produtores: userId={}", userId);
        return listPort.findByUserId(userId);
    }

}
