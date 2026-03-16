package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;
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
        try {
            FieldJpaEntity entity = mapper.toJpaEntity(field);
            FieldJpaEntity savedEntity = repository.save(entity);
            return mapper.toDomainEntity(savedEntity);
        } catch (Exception e) {
            log.error("Erro ao salvar talhao no banco: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(
                    FieldErrorCode.FIELD_CREATION_FAILED,
                    "Erro ao salvar talhao",
                    field.getId(),
                    e);
        }
    }

    @Override
    @Transactional
    public Field update(Field field) {
        log.debug("Atualizando talhao no banco: id={}", field.getId());
        try {
            FieldJpaEntity entity = mapper.toJpaEntity(field);
            FieldJpaEntity updatedEntity = repository.save(entity);
            return mapper.toDomainEntity(updatedEntity);
        } catch (Exception e) {
            log.error("Erro ao atualizar talhao no banco: id={}, erro={}", field.getId(), e.getMessage(), e);
            throw new FieldBusinessException(
                    FieldErrorCode.FIELD_UPDATE_FAILED,
                    "Erro ao atualizar talhao",
                    field.getId(),
                    e);
        }
    }

    @Override
    @Transactional
    public List<Field> saveAll(List<Field> fields) {
        log.debug("Salvando {} talhoes no banco em batch", fields.size());
        try {
            List<FieldJpaEntity> entities = fields.stream()
                    .map(mapper::toJpaEntity)
                    .toList();
            return repository.saveAll(entities).stream()
                    .map(mapper::toDomainEntity)
                    .toList();
        } catch (Exception e) {
            log.error("Erro ao salvar talhoes em batch no banco: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(
                    FieldErrorCode.FIELD_DEACTIVATION_FAILED,
                    "Erro ao salvar talhoes em batch",
                    null,
                    e);
        }
    }
}
