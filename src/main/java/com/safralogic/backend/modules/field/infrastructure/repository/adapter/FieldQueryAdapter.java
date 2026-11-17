package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldIdSearchPort;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetails;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;
import com.safralogic.backend.shared.search.LikeSearchPattern;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de persistência para as operações de LEITURA (Find, List) do Talhão.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldQueryAdapter implements FieldFindPort, FieldListPort, FieldIdSearchPort {

    private static final int IN_BATCH = 1000;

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
    public PageResult<Field> findAll(Long farmId, String userId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        try {
            // O pageable inteiro: na página sem limite, getPageNumber() lança UnsupportedOperationException.
            log.debug("Listando talhoes: farmId={}, userId={}, pageable={}", farmId, userId, pageable);

            Page<FieldJpaEntity> entities;
            if (farmId != null) {
                entities = repository.findAllByFarmIdAndFarmUserId(farmId, userId, pageable);
            } else {
                entities = repository.findAllByFarmUserId(userId, pageable);
            }

            return SpringPages.toResult(entities.map(mapper::toDomainEntity));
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

    @Override
    @Transactional(readOnly = true)
    public List<FieldOwnerSummary> findOwnerSummariesByUser(String userId) {
        try {
            return repository.findWithFarmByUserId(userId).stream()
                    .map(f -> new FieldOwnerSummary(f.getId(), f.getIdentification(), f.getFarm().getId(),
                            f.getFarm().getName(), f.getFarm().getUserId()))
                    .toList();
        } catch (Exception e) {
            log.error("Erro ao buscar talhoes do usuario: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões do usuário", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<FieldOwnerSummary> findOwnerSummariesByIds(Collection<Long> fieldIds) {
        if (fieldIds.isEmpty()) {
            return List.of();
        }
        try {
            // IN em lotes de 1000: a rotina diária pode juntar muitos talhões de uma vez.
            List<Long> ids = List.copyOf(fieldIds);
            List<FieldOwnerSummary> result = new ArrayList<>();
            for (int from = 0; from < ids.size(); from += IN_BATCH) {
                repository.findWithFarmByIds(ids.subList(from, Math.min(from + IN_BATCH, ids.size()))).stream()
                        .map(f -> new FieldOwnerSummary(f.getId(), f.getIdentification(), f.getFarm().getId(),
                            f.getFarm().getName(), f.getFarm().getUserId()))
                        .forEach(result::add);
            }
            return result;
        } catch (Exception e) {
            log.error("Erro ao buscar talhoes com dono: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões por ids", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findIdsByOwnerAndIdentification(String userId, String term) {
        try {
            return repository.findIdsByUserIdAndIdentificationLike(userId, LikeSearchPattern.of(term),
                    LikeSearchPattern.ACCENTS, LikeSearchPattern.PLAIN);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar talhoes pelo nome: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões pelo nome", null, e);
        }
    }
}
