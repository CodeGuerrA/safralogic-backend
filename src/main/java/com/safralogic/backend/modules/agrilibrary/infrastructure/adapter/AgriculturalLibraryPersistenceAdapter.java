package com.safralogic.backend.modules.agrilibrary.infrastructure.adapter;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.DeleteAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.ListAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.infrastructure.exception.AgriLibraryPersistenceException;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adaptador de infraestrutura para persistência da Biblioteca Agrícola.
 * Implementa as portas de saída do domínio para operações de CRUD e busca
 * paginada.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgriculturalLibraryPersistenceAdapter
        implements SaveAgriLibraryPort, FindAgriLibraryPort, DeleteAgriLibraryPort, ListAgriLibraryPort {

    private static final String CONTEXT_ERROR_LOG = "contexto: id={}, erro={}";

    private final AgriculturalLibraryRepository repository;

    @Override
    public AgriculturalLibrary save(AgriculturalLibrary entity) {
        log.debug("Saving agricultural library item: name={}, userId={}", entity.getName(), entity.getUserId());
        try {
            AgriculturalLibraryJpaEntity jpaEntity = toJpaEntity(entity);
            AgriculturalLibraryJpaEntity saved = repository.save(jpaEntity);
            return toDomainEntity(saved);
        } catch (Exception e) {
            log.error(CONTEXT_ERROR_LOG, entity.getId(), e.getMessage(), e);
            throw new AgriLibraryPersistenceException("Erro ao salvar item na biblioteca agricola", entity.getId(), e);
        }
    }

    @Override
    public Optional<AgriculturalLibrary> findByIdAndUserId(Long id, String userId) {
        log.debug("Finding agricultural library item in DB: id={}, userId={}", id, userId);
        try {
            return repository.findByIdAndUserId(id, userId).map(this::toDomainEntity);
        } catch (Exception e) {
            log.error(CONTEXT_ERROR_LOG, id, e.getMessage(), e);
            throw new AgriLibraryPersistenceException("Erro ao buscar item na biblioteca agricola", id, e);
        }
    }

    @Override
    public void delete(Long id) {
        log.debug("Deactivating agricultural library item in DB: id={}", id);
        try {
            repository.findById(id).ifPresent(entity -> {
                entity.setActive(false);
                repository.save(entity);
            });
        } catch (Exception e) {
            log.error(CONTEXT_ERROR_LOG, id, e.getMessage(), e);
            throw new AgriLibraryPersistenceException("Erro ao excluir item da biblioteca agricola", id, e);
        }
    }

    @Override
    public Page<AgriculturalLibrary> search(String userId, AgriculturalLibraryType type, String name, Pageable pageable) {
        log.debug("Searching agricultural library items in DB: userId={}, type={}, name={}", userId, type, name);
        try {
            String sanitizedName = name != null ? name.trim().replaceAll("[%_\\\\]", "") : null;
            if (sanitizedName != null && sanitizedName.isEmpty()) {
                sanitizedName = null;
            }
            return repository.search(userId, type, sanitizedName, pageable).map(this::toDomainEntity);
        } catch (Exception e) {
            log.error(CONTEXT_ERROR_LOG, userId, e.getMessage(), e);
            throw new AgriLibraryPersistenceException("Erro ao pesquisar itens da biblioteca agricola", null, e);
        }
    }

    private AgriculturalLibraryJpaEntity toJpaEntity(AgriculturalLibrary domain) {
        if (domain == null)
            return null;
        return AgriculturalLibraryJpaEntity.builder()
                .id(domain.getId())
                .name(domain.getName())
                .type(domain.getType())
                .userId(domain.getUserId())
                .active(domain.isActive())
                .build();
    }

    private AgriculturalLibrary toDomainEntity(AgriculturalLibraryJpaEntity jpaEntity) {
        if (jpaEntity == null)
            return null;
        return AgriculturalLibrary.builder()
                .id(jpaEntity.getId())
                .name(jpaEntity.getName())
                .type(jpaEntity.getType())
                .userId(jpaEntity.getUserId())
                .active(jpaEntity.isActive())
                .build();
    }
}
