package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetails;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de persistência para as operações de LEITURA (Find, List) do Talhão.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldQueryAdapter implements FieldFindPort, FieldListPort {

    private final FieldRepository repository;
    private final FieldPersistenceMapper mapper;
    private final FieldMapperDetails fieldMapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<Field> findById(Long id) {
        try {
            log.debug("Buscando talhao por id na base de dados: id={}", id);
            return repository.findById(id).map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro na busca de talhao: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhao por ID", id, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Field> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId) {
        try {
            return repository.findByCreatedByAndClientRequestId(createdBy, clientRequestId)
                    .map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro na busca de talhao por clientRequestId: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED,
                    "Erro ao buscar talhao por identificador de envio", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Field> findByIdAndFarmId(Long id, Long farmId) {
        try {
            log.debug("Buscando talhao por id e farmId: id={}, farmId={}", id, farmId);
            return repository.findByIdAndFarmId(id, farmId).map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro na busca de talhao por farmId: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhao por ID e Farm ID",
                    id, e); // Updated this line
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Field> findByFarmId(Long farmId) {
        try {
            log.debug("Listando talhoes da fazenda de forma completa (sem paginação): farmId={}", farmId);
            return repository.findByFarmId(farmId).stream()
                    .map(mapper::toDomainEntity)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro na listagem completa de talhoes por fazenda: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao listar talhoes", farmId, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Field> findAll(Long farmId, String userId, Pageable pageable) {
        try {
            log.debug("Listando talhoes: farmId={}, userId={}, page={}, size={}",
                    farmId, userId, pageable.getPageNumber(), pageable.getPageSize());

            Page<FieldJpaEntity> entities;
            if (farmId != null) {
                entities = repository.findAllByFarmIdAndFarmUserId(farmId, userId, pageable);
            } else {
                entities = repository.findAllByFarmUserId(userId, pageable);
            }

            return entities.map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro na listagem de talhoes: farmId={}, userId={}, erro={}", farmId, userId, e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao listar talhoes", farmId, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Field> findFieldByIdentification(String userId, String identification) {
        try {
            log.debug("Buscando talhao por identificacao: userId={}, identification={}", userId, identification);
            List<FieldJpaEntity> entities = repository.findByUserIdAndIdentification(userId, identification);
            return entities.stream()
                    .findFirst()
                    .map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro na busca de talhao por identificacao: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED,
                    "Erro ao buscar talhao por identificação",
                    null, e);
        }
    }

    // busque os talhoes pelo nome da fazenda, usado no tool de listar talhoes
    @Override
    @Transactional(readOnly = true)
    public List<FieldResponseDetails> findByFarmName(String farmName, String userId) {
        try {
            log.debug("Buscando talhoes por nome da fazenda: userId={}, farmName={}", userId, farmName);
            return repository.findByFarmNameAndUserId(farmName, userId).stream()
                    .map(fieldMapper::toDetails)
                    .toList();
        } catch (Exception e) {
            log.error("Erro na busca de talhoes por nome da fazenda: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED,
                    "Erro ao buscar talhoes por nome da fazenda",
                    null, e);
        }
    }
}
