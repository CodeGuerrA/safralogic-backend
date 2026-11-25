package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.domain.port.FieldCountsByFarmReader;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldCountByFarm;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;

import com.safralogic.backend.shared.util.IdBatches;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA da contagem de talhões ativos por fazenda, em uma consulta agrupada para o lote inteiro.
 * A tabela de talhões é deste módulo: a fazenda pede o número pela porta, no lugar do subselect que a
 * {@code @Formula} dela fazia direto na tabela alheia.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FieldCountsByFarmAdapter implements FieldCountsByFarmReader {

    private final FieldRepository repository;

    @Override
    public Map<Long, Integer> countActiveByFarmIds(Collection<Long> farmIds) {
        if (farmIds.isEmpty()) {
            return Map.of();
        }
        try {
            Map<Long, Integer> counts = new HashMap<>();
            // Em lotes: a lista sem página passa todos os ids, e o IN não pode crescer sem limite.
            for (List<Long> batch : IdBatches.of(farmIds)) {
                for (FieldCountByFarm row : repository.countActiveByFarmIds(batch)) {
                    counts.put(row.farmId(), Math.toIntExact(row.total()));
                }
            }
            return counts;
        } catch (DataAccessException e) {
            log.error("Erro ao contar os talhoes por fazenda: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao contar os talhões das fazendas",
                    null, e);
        }
    }
}
