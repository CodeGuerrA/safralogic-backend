package com.safralogic.backend.modules.farm.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmListPort;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela listagem de fazendas de um produtor.
 * Valida que o produtor existe e está ativo antes de listar as fazendas.
 * Opção B: fazendas de produtores inativos ficam invisíveis automaticamente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ListFarmService {

        private final FarmListPort listPort;
        private final ProducerFindPort producerFindPort;

        /**
         * Lista todas as fazendas ativas de um produtor com paginação.
         * Se o produtor estiver inativo, lança ProducerNotFoundException.
         *
         * @param producerId ID do produtor
         * @param pageable   parâmetros de paginação
         * @return página de fazendas
         * @throws ProducerNotFoundException se o produtor não existir ou estiver
         *                                   inativo
         */
        public Page<Farm> execute(Long producerId, String userId, Pageable pageable) {
                // O pageable inteiro, e não getPageNumber(): a página sem limite (Pageable.unpaged(), que o
                // estoque usa para os ids das fazendas ativas) lança UnsupportedOperationException nesses métodos.
                log.debug("Listando fazendas: producerId={}, userId={}, pageable={}", producerId, userId, pageable);

                if (producerId != null) {
                        producerFindPort.findById(producerId, userId)
                                        .orElseThrow(() -> new ProducerNotFoundException(
                                                        ProducerErrorCode.PRODUCER_NOT_FOUND,
                                                        "Produtor não encontrado", producerId));
                }

                Page<Farm> farms = SpringPages.toPage(
                                listPort.listAll(producerId, userId, SpringPages.toQuery(pageable)), pageable);

                log.debug("Fazendas listadas: total={}", farms.getTotalElements());
                return farms;
        }
}
