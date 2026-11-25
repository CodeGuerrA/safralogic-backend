package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter;

import java.util.UUID;
import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.*;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE PERSISTÊNCIA: Responsável por gerenciar o ciclo de vida dos itens
 * da biblioteca agrícola.
 * Centraliza persistência, busca e soft-delete.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgriculturalLibraryPersistenceAdapter
        implements SaveAgriLibraryPort, FindAgriLibraryPort, DeleteAgriLibraryPort, ListAgriLibraryPort,
        UpdateAgriLibraryPort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_agri_library_user_client_request";
    /** Índice único parcial criado por docs/sql/2026-11-agri-library-unique-name.sql. */
    private static final String UNIQUE_NAME_INDEX = "uk_agri_library_user_name_active";

    private final AgriculturalLibraryRepository repository;
    private final AgriculturalLibraryPersistenceMapper persistenceMapper;
    private final IfMatchPrecondition ifMatch;

    @Override
    @Transactional
    public AgriculturalLibrary save(AgriculturalLibrary entity) {
        log.debug("Persistindo item na biblioteca agricola: name={}, userId={}", entity.getName(), entity.getUserId());
        try {
            AgriculturalLibraryJpaEntity jpaEntity = persistenceMapper.toJpaEntity(entity);
            AgriculturalLibraryJpaEntity saved = repository.saveAndFlush(jpaEntity); // a constraint estoura aqui
            return persistenceMapper.toDomainEntity(saved);
        } catch (DataAccessException e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: userId={}", entity.getUserId());
                throw new DuplicateClientRequestException(e);
            }
            throwIfNameTaken(e, entity);
            log.error("Erro ao salvar item na biblioteca: erro={}", e.getMessage(), e);
            throw new AgriLibraryBusinessException(
                    AgriLibraryErrorCode.AGRILIBRARY_CREATION_FAILED,
                    "Erro ao salvar item na biblioteca",
                    entity.getId(),
                    e);
        }
    }

    @Override
    @Transactional
    public AgriculturalLibrary update(AgriculturalLibrary entity) {
        log.debug("Atualizando item na biblioteca agricola: id={}, name={}", entity.getId(), entity.getName());
        try {
            // PUT com If-Match: trava a linha e confere a versão na mesma transação da gravação.
            ifMatch.verify(repository.lockByIdAndUserId(entity.getId(), entity.getUserId()));
            AgriculturalLibraryJpaEntity jpaEntity = persistenceMapper.toJpaEntity(entity);
            // saveAndFlush: o @PreUpdate roda no flush; sem ele o ETag da resposta seria o da versão anterior.
            AgriculturalLibraryJpaEntity saved = repository.saveAndFlush(jpaEntity);
            return persistenceMapper.toDomainEntity(saved);
        } catch (DataAccessException e) {
            throwIfNameTaken(e, entity);
            log.error("Erro ao atualizar item na biblioteca: id={}, erro={}", entity.getId(), e.getMessage(), e);
            throw new AgriLibraryBusinessException(
                    AgriLibraryErrorCode.AGRILIBRARY_UPDATE_FAILED,
                    "Erro ao atualizar item na biblioteca",
                    entity.getId(),
                    e);
        }
    }

    /** Dois envios simultâneos passaram juntos pela conferência do serviço: o banco barrou o segundo. */
    private static void throwIfNameTaken(DataAccessException e, AgriculturalLibrary entity) {
        if (ClientRequestConstraints.violates(e, UNIQUE_NAME_INDEX)) {
            log.info("Nome repetido barrado pelo índice único: userId={}", entity.getUserId());
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_NAME_ALREADY_EXISTS,
                    "Já existe um item com este nome na biblioteca", entity.getId(), e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AgriculturalLibrary> findByIdAndUserId(Long id, String userId) {
        log.debug("Buscando item por id e userId: id={}, userId={}", id, userId);
        try {
            return repository.findByIdAndUserId(id, userId).map(persistenceMapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro na busca de item da biblioteca: id={}, erro={}", id, e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao buscar item na biblioteca", id, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AgriculturalLibrary> findByUserIdAndClientRequestId(String userId, UUID clientRequestId) {
        try {
            return repository.findByUserIdAndClientRequestId(userId, clientRequestId)
                    .map(persistenceMapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro na busca de item da biblioteca por clientRequestId: erro={}", e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao buscar item na biblioteca por identificador de envio", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgriculturalLibrary> findAllByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        try {
            return repository.findAllById(ids).stream().map(persistenceMapper::toDomainEntity).toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar itens da biblioteca por ids: erro={}", e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao buscar itens da biblioteca por ids", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgriculturalLibrary> findByUserId(String userId) {
        log.debug("Listando itens da biblioteca por usuario: userId={}", userId);
        try {
            return repository.findByUserId(userId).stream()
                    .map(persistenceMapper::toDomainEntity)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro na listagem de bibliotecas do usuario: userId={}, erro={}", userId, e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao buscar bibliotecas do usuario", null, e);
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        log.debug("Inativando item da biblioteca (Soft Delete): id={}", id);
        try {
            repository.findById(id).ifPresent(entity -> {
                entity.setActive(false);
                entity.setDeactivatedAt(nowDateTime());
                repository.save(entity);
            });
        } catch (DataAccessException e) {
            log.error("Erro ao inativar item da biblioteca: id={}, erro={}", id, e.getMessage(), e);
            throw new AgriLibraryBusinessException(
                    AgriLibraryErrorCode.AGRILIBRARY_DEACTIVATION_FAILED,
                    "Erro ao excluir item da biblioteca agricola",
                    id,
                    e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AgriculturalLibrary> search(String userId, AgriculturalLibraryType type, String name,
            PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Pesquisando itens da biblioteca: userId={}, type={}, name={}", userId, type, name);
        try {
            String sanitizedName = name != null ? name.trim().replaceAll("[%_\\\\]", "") : null;
            if (sanitizedName != null && sanitizedName.isEmpty()) {
                sanitizedName = null;
            }
            return SpringPages.toResult(
                    repository.search(userId, type, sanitizedName, pageable).map(persistenceMapper::toDomainEntity));
        } catch (DataAccessException e) {
            log.error("Erro ao pesquisar itens da biblioteca: userId={}, erro={}", userId, e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao pesquisar itens da biblioteca", null, e);
        }
    }

    @Override
    @Transactional
    public List<AgriculturalLibrary> saveAll(List<AgriculturalLibrary> entities) {
        log.debug("Salvando {} itens da biblioteca em batch", entities.size());
        try {
            List<AgriculturalLibraryJpaEntity> jpaEntities = entities.stream()
                    .map(persistenceMapper::toJpaEntity)
                    .toList();
            return repository.saveAll(jpaEntities).stream()
                    .map(persistenceMapper::toDomainEntity)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao salvar itens da biblioteca em batch: erro={}", e.getMessage(), e);
            throw new AgriLibraryBusinessException(
                    AgriLibraryErrorCode.AGRILIBRARY_DEACTIVATION_FAILED,
                    "Erro ao salvar itens da biblioteca em batch",
                    null,
                    e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsActiveByName(String userId, String name, Long excludeId) {
        try {
            return excludeId == null
                    ? repository.existsByUserIdAndNameIgnoreCase(userId, name)
                    : repository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, excludeId);
        } catch (DataAccessException e) {
            log.error("Erro ao conferir nome repetido na biblioteca: userId={}, erro={}", userId, e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao conferir nome repetido na biblioteca", excludeId, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AgriculturalLibrary> findByNameAndUserId(String name, String userId) {
        log.debug("Buscando item da biblioteca por nome: name={}, userId={}", name, userId);
        try {
            return repository.findByNameAndUserId(name, userId).map(persistenceMapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar item da biblioteca por nome: name={}, userId={}, erro={}", name, userId,
                    e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao buscar item da biblioteca por nome", null, e);
        }
    }
}
