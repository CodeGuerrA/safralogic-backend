package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerRef;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerByIdsReader;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA para quem está fora do módulo: o nome dos produtores de uma lista de ids, em uma consulta.
 * Fica numa classe própria (um papel, uma porta) para o papel novo não mexer no adaptador de consulta do módulo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProducerLookupAdapter implements ProducerByIdsReader {

    private final ProducerRepository producerRepository;

    @Override
    public List<ProducerRef> findAllByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        try {
            return producerRepository.findAllById(ids).stream()
                    .map(producer -> new ProducerRef(producer.getId(), producer.getName()))
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar produtores por ids: {}", e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao buscar produtores por ids", null, e);
        }
    }
}
