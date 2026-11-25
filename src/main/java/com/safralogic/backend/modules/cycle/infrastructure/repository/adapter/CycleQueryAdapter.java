package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.domain.port.FarmIdsByProducerReader;
import com.safralogic.backend.modules.field.domain.port.FieldIdsByFarmsReader;
import com.safralogic.backend.modules.field.domain.port.FieldOwnershipReader;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleIdSearchPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;

import com.safralogic.backend.shared.search.LikeSearchPattern;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CycleQueryAdapter implements CycleFindPort, CycleListPort, CycleIdSearchPort {

    private final CycleRepository repository;
    private final CyclePersistenceMapper mapper;
    private final FieldIdsByFarmsReader fieldIdsReader;
    private final FarmIdsByProducerReader farmIdsByProducer;
    private final FieldOwnershipReader ownedFields;

    @Override
    @Transactional(readOnly = true)
    public Optional<Cycle> findById(Long id) {
        try {
            log.debug("Buscando ciclo por id: id={}", id);
            return repository.findById(id).map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ciclo: id={}, erro={}", id, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao buscar ciclo por ID", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cycle> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId) {
        try {
            return repository.findByCreatedByAndClientRequestId(createdBy, clientRequestId)
                    .map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ciclo por clientRequestId: erro={}", e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao buscar ciclo por identificador de envio", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cycle> findActiveByFieldId(Long fieldId) {
        try {
            log.debug("Buscando ciclo ativo do talhao: fieldId={}", fieldId);
            return repository.findByFieldIdAndStatus(fieldId, CycleStatus.ACTIVE)
                    .map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ciclo ativo: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao buscar ciclo ativo do talhão", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsActiveByFieldId(Long fieldId) {
        try {
            return repository.existsByFieldIdAndStatus(fieldId, CycleStatus.ACTIVE);
        } catch (DataAccessException e) {
            log.error("Erro ao conferir safra ativa do talhão: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao conferir safra ativa do talhão", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsActiveByFarmId(Long farmId) {
        try {
            return existsActiveOnFields(fieldIdsReader.findFieldIdsByFarmIds(List.of(farmId)));
        } catch (DataAccessException e) {
            log.error("Erro ao conferir safra ativa da fazenda: farmId={}, erro={}", farmId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao conferir safra ativa da fazenda", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsActiveByProducerId(Long producerId) {
        try {
            return existsActiveOnFields(
                    fieldIdsReader.findFieldIdsByFarmIds(farmIdsByProducer.findIdsByProducerId(producerId)));
        } catch (DataAccessException e) {
            log.error("Erro ao conferir safra ativa do produtor: producerId={}, erro={}", producerId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao conferir safra ativa do produtor", e);
        }
    }

    private boolean existsActiveOnFields(List<Long> fieldIds) {
        return !fieldIds.isEmpty() && repository.existsByFieldIdInAndStatus(fieldIds, CycleStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cycle> findAllByFieldId(Long fieldId) {
        try {
            log.debug("Listando ciclos do talhao: fieldId={}", fieldId);
            return repository.findAllByFieldId(fieldId).stream()
                    .map(mapper::toDomainEntity)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar ciclos do talhao: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao listar ciclos do talhão", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findIdsByOwnerAndName(String userId, String term) {
        try {
            // O dono da safra é o do talhão: os talhões dele vêm do módulo de talhões.
            List<Long> fieldIds = ownedFields.findOwnedFieldIds(userId);
            if (fieldIds.isEmpty()) {
                return List.of();
            }
            return repository.findIdsByFieldIdInAndNameLike(fieldIds, LikeSearchPattern.of(term),
                    LikeSearchPattern.ACCENTS, LikeSearchPattern.PLAIN);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar safras pelo nome: erro={}", e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_READ_FAILED,
                    "Erro ao buscar safras pelo nome", e);
        }
    }
}
