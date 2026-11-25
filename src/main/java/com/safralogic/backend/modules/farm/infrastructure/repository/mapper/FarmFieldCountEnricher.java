package com.safralogic.backend.modules.farm.infrastructure.repository.mapper;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FieldCountsByFarmReader;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * Preenche a quantidade de talhões de cada fazenda lida. Os talhões moram em outro módulo, então a fazenda
 * pede o número pela porta dele, em uma consulta agrupada para o lote inteiro (a página ou a lista), no
 * lugar do subselect na tabela alheia que a {@code @Formula} fazia. Fazenda que não aparece no mapa tem zero.
 */
@Component
@RequiredArgsConstructor
public class FarmFieldCountEnricher {

    private final FieldCountsByFarmReader fieldCounts;

    public Farm enrich(Farm farm) {
        enrichAll(List.of(farm));
        return farm;
    }

    public List<Farm> enrichAll(List<Farm> farms) {
        if (farms.isEmpty()) {
            return farms;
        }
        Map<Long, Integer> counts = countsByFarmId(farms.stream().map(Farm::getId).toList());
        farms.forEach(farm -> farm.assignFieldCount(counts.getOrDefault(farm.getId(), 0)));
        return farms;
    }

    /**
     * A contagem por id, para quem monta o resultado sem passar pelo domínio (a lista de detalhes). A falha
     * da porta do outro módulo vira o erro de leitura da própria fazenda: a rota de fazenda não vaza código
     * de talhão.
     */
    public Map<Long, Integer> countsByFarmId(Collection<Long> farmIds) {
        if (farmIds.isEmpty()) {
            return Map.of();
        }
        try {
            return fieldCounts.countActiveByFarmIds(farmIds);
        } catch (BusinessException e) {
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao contar os talhões das fazendas",
                    null, e);
        }
    }
}
