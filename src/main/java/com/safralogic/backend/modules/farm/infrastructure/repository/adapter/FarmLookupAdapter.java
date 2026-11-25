package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmIdsByNameReader;
import com.safralogic.backend.modules.farm.domain.port.FarmIdsByOwnerReader;
import com.safralogic.backend.modules.farm.domain.port.FarmIdsByProducerReader;
import com.safralogic.backend.modules.farm.domain.port.FarmOwnershipReader;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA para quem está fora do módulo e só precisa de ids ou de um "sim/não" sobre fazendas
 * (talhão, safra, operação e visita conferem o dono por aqui, sem juntar a tabela de fazendas). Cada papel é
 * uma porta própria; o adaptador só reúne as consultas que o repositório já responde.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FarmLookupAdapter
        implements FarmIdsByOwnerReader, FarmIdsByProducerReader, FarmIdsByNameReader, FarmOwnershipReader {

    private final FarmRepository farmRepository;

    @Override
    public List<Long> findIdsByOwner(String userId) {
        try {
            return farmRepository.findIdsByUserId(userId);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ids das fazendas do usuario: erro={}", e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao buscar fazendas do usuário", null,
                    e);
        }
    }

    @Override
    public List<Long> findIdsByProducerId(Long producerId) {
        try {
            return farmRepository.findIdsByProducerId(producerId);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazendas do produtor: producerId={}, erro={}", producerId, e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao buscar fazendas do produtor", null,
                    e);
        }
    }

    @Override
    public List<Long> findIdsByName(String name, String userId) {
        try {
            return farmRepository.findByNameAndUserId(name, userId).stream().map(FarmJpaEntity::getId).toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazendas por nome: name={}, erro={}", name, e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao buscar fazendas por nome", null,
                    e);
        }
    }

    @Override
    public boolean isFarmOwnedBy(Long farmId, String userId) {
        try {
            return farmRepository.findByIdAndUserId(farmId, userId).isPresent();
        } catch (DataAccessException e) {
            log.error("Erro ao conferir o dono da fazenda: farmId={}, erro={}", farmId, e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "Erro ao conferir o dono da fazenda",
                    farmId, e);
        }
    }
}
