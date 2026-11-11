package com.safralogic.backend.modules.producer.application.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerSearchPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela busca de produtores por nome ou documento.
 * Utilizado pela barra de pesquisa do frontend.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchProducerService {

    private final ProducerSearchPort searchPort;

    public Page<Producer> execute(String userId, String query, Pageable pageable) {
        log.info("Buscando produtores para o userId={}: query='{}', page={}, size={}", userId, query,
                pageable.getPageNumber(), pageable.getPageSize());

        Page<Producer> result = SpringPages.toPage(
                searchPort.search(userId, query, SpringPages.toQuery(pageable)), pageable);

        log.info("Busca concluída: query='{}', total={}", query, result.getTotalElements());
        return result;
    }

    public List<Producer> execute(String userId, String name) {
        log.info("Buscando produtores por nome para o userId={}: name='{}'", userId, name);
        return searchPort.findByName(userId, name);
    }
}
