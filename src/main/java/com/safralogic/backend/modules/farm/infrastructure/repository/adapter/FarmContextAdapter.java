package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmContext;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmContextReader;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerRef;
import com.safralogic.backend.modules.producer.domain.port.ProducerByIdsReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA para quem está fora do módulo: fazenda com dono e produtor. O nome do produtor vem da
 * porta do módulo dele, em lote, no lugar da junção que a associação JPA fazia.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FarmContextAdapter implements FarmContextReader {

    private final FarmRepository farmRepository;
    private final ProducerByIdsReader producerReader;

    @Override
    public List<FarmContext> findByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        try {
            return withProducers(farmRepository.findAllById(ids));
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazendas por ids: erro={}", e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao buscar fazendas por ids", null, e);
        }
    }

    @Override
    public List<FarmContext> findByOwner(String userId) {
        try {
            return withProducers(farmRepository.findByUserId(userId));
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazendas do usuario: erro={}", e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao buscar fazendas do usuário", null,
                    e);
        }
    }

    private List<FarmContext> withProducers(List<FarmJpaEntity> farms) {
        if (farms.isEmpty()) {
            return List.of();
        }
        List<Long> producerIds = farms.stream().map(FarmJpaEntity::getProducerId).distinct().toList();
        Map<Long, String> names = new HashMap<>();
        for (ProducerRef producer : producerReader.findAllByIds(producerIds)) {
            names.put(producer.id(), producer.name());
        }
        return farms.stream()
                .map(f -> new FarmContext(f.getId(), f.getName(), f.getCity(), f.getState(), f.getUserId(),
                        f.getProducerId(), names.get(f.getProducerId())))
                .toList();
    }
}
