package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;
import com.safralogic.backend.modules.field.infrastructure.exception.FieldPersistenceException;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de persistência para as operações de ESCRITA (Save, Update) do
 * Talhão.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldPersistenceAdapter implements FieldSavePort, FieldUpdatePort {

    private final FieldRepository repository;
    private final FieldPersistenceMapper mapper;

    @Override
    @Transactional
    public Field save(Field field) {
        log.debug("Persistindo novo talhao/soft delete: identification={}", field.getIdentification());
        return persist(field);
    }

    @Override
    @Transactional
    public Field update(Field field) {
        log.debug("Atualizando talhao: id={}", field.getId());
        return persist(field);
    }

    private Field persist(Field field) {
        try {
            // Converte domínio para JPA (dispara o método default do mapper para vincular o farmId)
            FieldJpaEntity entity = mapper.toJpaEntity(field);
            FieldJpaEntity savedEntity = repository.save(entity);
            return mapper.toDomainEntity(savedEntity);
        } catch (Exception e) {
            log.error("Erro ao persistir talhao: erro={}", e.getMessage(), e);
            throw new FieldPersistenceException(
                    "Erro ao salvar talhao",
                    field.getId(),
                    e);
        }
    }
}
