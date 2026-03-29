package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE ESCRITA: Responsável por persistir e atualizar fazendas no banco.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - FarmSavePort: salva uma fazenda (nova, atualizada ou após soft delete)
 * - FarmUpdatePort: persiste atualizações de uma fazenda existente
 *
 * SEGURANÇA: Toda escrita é feita via PreparedStatements do JPA/Hibernate.
 * Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional
public class FarmPersistenceAdapter implements FarmSavePort, FarmUpdatePort {

    private final FarmRepository farmRepository;
    private final FarmPersistenceMapper mapper;

    /**
     * Salva ou atualiza uma fazenda no banco.
     * Usado tanto para criação quanto para soft delete (farm.deactivate() →
     * save()).
     */
    @Override
    public Farm save(Farm farm) {
        log.debug("Salvando fazenda no banco: producerId={}", farm.getProducerId());
        try {
            // Converte domínio para JPA (dispara o método default do mapper para vincular o
            // producerId)
            FarmJpaEntity entity = mapper.toJpaEntity(farm);
            FarmJpaEntity saved = farmRepository.save(entity);
            log.info("Fazenda salva no banco com sucesso: id={}", saved.getId());
            return mapper.toDomain(saved);
        } catch (DataAccessException e) {
            log.error("Erro ao salvar fazenda no banco: producerId={}, erro={}", farm.getProducerId(), e.getMessage(),
                    e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_CREATION_FAILED,
                    "Erro ao salvar fazenda",
                    farm.getId(),
                    e);
        }
    }

    /**
     * Persiste atualizações de dados de uma fazenda existente.
     */
    @Override
    public Farm update(Farm farm) {
        log.debug("Atualizando fazenda no banco: id={}", farm.getId());
        try {
            // Converte domínio para JPA (dispara o método default do mapper para vincular o
            // producerId)
            FarmJpaEntity entity = mapper.toJpaEntity(farm);
            FarmJpaEntity updated = farmRepository.save(entity);
            log.info("Fazenda atualizada no banco com sucesso: id={}", updated.getId());
            return mapper.toDomain(updated);
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar fazenda no banco: id={}, erro={}", farm.getId(), e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_UPDATE_FAILED,
                    "Erro ao atualizar fazenda",
                    farm.getId(),
                    e);
        }
    }

    @Override
    public List<Farm> saveAll(List<Farm> farms) {
        log.debug("Salvando {} fazendas no banco", farms.size());
        try {
            List<FarmJpaEntity> entities = farms.stream()
                    .map(mapper::toJpaEntity)
                    .toList();
            return farmRepository.saveAll(entities).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao salvar fazendas no banco: erro={}", e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_DEACTIVATION_FAILED,
                    "Erro ao salvar fazendas",
                    null,
                    e);
        }
    }
}
