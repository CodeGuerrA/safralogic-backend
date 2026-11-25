package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.field.domain.port.FieldRestorePort;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.farm.domain.port.FarmOwnershipReader;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de persistência para as operações de ESCRITA (Save, Update) do
 * Talhão.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldPersistenceAdapter implements FieldSavePort, FieldUpdatePort, FieldRestorePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_fields_created_by_client_request";

    private final FieldRepository repository;
    private final FieldPersistenceMapper mapper;
    private final IfMatchPrecondition ifMatch;
    private final FarmOwnershipReader farmOwnership;

    @Override
    @Transactional
    public Field save(Field field) {
        log.debug("Persistindo novo talhao/soft delete: identification={}", field.getIdentification());
        try {
            FieldJpaEntity entity = mapper.toJpaEntity(field);
            FieldJpaEntity savedEntity = repository.saveAndFlush(entity); // a constraint estoura aqui
            return mapper.toDomainEntity(savedEntity);
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
        } catch (Exception e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: createdBy={}", field.getCreatedBy());
                throw new DuplicateClientRequestException(e);
            }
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
            // PUT com If-Match: trava a linha e confere a versão na mesma transação da gravação.
            ifMatch.verify(repository.lockById(field.getId()));
            FieldJpaEntity entity = mapper.toJpaEntity(field);
            // saveAndFlush: o @PreUpdate roda no flush; sem ele o ETag da resposta seria o da versão anterior.
            FieldJpaEntity updatedEntity = repository.saveAndFlush(entity);
            return mapper.toDomainEntity(updatedEntity);
        } catch (PreconditionFailedException e) {
            throw e;
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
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
    public Optional<Field> restore(Long id, String userId) {
        // Só o talhão excluído, de uma fazenda ativa que é do usuário (a fazenda é conferida no módulo dela).
        Long farmId = repository.findInactiveFarmId(id);
        if (farmId == null || !farmOwnership.isFarmOwnedBy(farmId, userId)) {
            return Optional.empty();
        }
        repository.reactivate(id, BrazilDateTime.nowDateTime());
        return repository.findById(id).map(mapper::toDomainEntity);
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
