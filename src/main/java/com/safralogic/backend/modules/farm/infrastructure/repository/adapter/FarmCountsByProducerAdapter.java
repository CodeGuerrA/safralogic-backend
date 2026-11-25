package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmCountByProducer;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.producer.domain.port.FarmCountsByProducerReader;

import com.safralogic.backend.shared.util.IdBatches;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA da contagem de fazendas ativas por produtor, em uma consulta agrupada para o lote
 * inteiro. A tabela de fazendas é deste módulo: o produtor pede o número pela porta, no lugar do subselect
 * que a {@code @Formula} dele fazia direto na tabela alheia.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FarmCountsByProducerAdapter implements FarmCountsByProducerReader {

    private final FarmRepository repository;

    @Override
    public Map<Long, Integer> countActiveByProducerIds(Collection<Long> producerIds) {
        if (producerIds.isEmpty()) {
            return Map.of();
        }
        try {
            Map<Long, Integer> counts = new HashMap<>();
            // Em lotes: a lista sem página passa todos os ids, e o IN não pode crescer sem limite.
            for (List<Long> batch : IdBatches.of(producerIds)) {
                for (FarmCountByProducer row : repository.countActiveByProducerIds(batch)) {
                    counts.put(row.producerId(), Math.toIntExact(row.total()));
                }
            }
            return counts;
        } catch (DataAccessException e) {
            log.error("Erro ao contar as fazendas por produtor: erro={}", e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao contar as fazendas dos produtores",
                    null, e);
        }
    }
}
