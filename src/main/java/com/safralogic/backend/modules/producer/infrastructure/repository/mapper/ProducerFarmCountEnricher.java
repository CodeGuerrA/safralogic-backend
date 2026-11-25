package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.FarmCountsByProducerReader;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * Preenche a quantidade de fazendas de cada produtor lido. As fazendas moram em outro módulo, então o
 * produtor pede o número pela porta dele, em uma consulta agrupada para o lote inteiro (a página ou a
 * lista), no lugar do subselect na tabela alheia que a {@code @Formula} fazia. Produtor que não aparece no
 * mapa tem zero.
 */
@Component
@RequiredArgsConstructor
public class ProducerFarmCountEnricher {

    private final FarmCountsByProducerReader farmCounts;

    public Producer enrich(Producer producer) {
        enrichAll(List.of(producer));
        return producer;
    }

    public List<Producer> enrichAll(List<Producer> producers) {
        if (producers.isEmpty()) {
            return producers;
        }
        Map<Long, Integer> counts = countsByProducerId(producers.stream().map(Producer::getId).toList());
        producers.forEach(producer -> producer.assignFarmCount(counts.getOrDefault(producer.getId(), 0)));
        return producers;
    }

    /**
     * A contagem por id, para quem monta o resultado sem passar pelo domínio (a lista de detalhes). A falha
     * da porta do outro módulo vira o erro de leitura do próprio produtor: a rota de produtor não vaza
     * código de fazenda.
     */
    public Map<Long, Integer> countsByProducerId(Collection<Long> producerIds) {
        if (producerIds.isEmpty()) {
            return Map.of();
        }
        try {
            return farmCounts.countActiveByProducerIds(producerIds);
        } catch (BusinessException e) {
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro ao contar as fazendas dos produtores", null, e);
        }
    }
}
