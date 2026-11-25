package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmContext;
import com.safralogic.backend.modules.farm.domain.port.FarmContextReader;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldContextReader;
import com.safralogic.backend.modules.field.domain.port.FieldIdsByFarmsReader;
import com.safralogic.backend.modules.field.domain.port.FieldOwnershipReader;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA para quem está fora do módulo (operação, safra, visita, alertas): o dono de um talhão é o
 * da fazenda, que mora em outro módulo, então o dono, a fazenda e o produtor vêm das portas do módulo de
 * fazendas, em lote, no lugar da junção que a associação JPA fazia.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldContextAdapter implements FieldContextReader, FieldOwnershipReader, FieldIdsByFarmsReader {

    private static final int IN_BATCH = 1000;

    private final FieldRepository repository;
    private final FarmContextReader farmReader;
    private final FarmFindPort farmFinder;

    @Override
    @Transactional(readOnly = true)
    public List<FieldContext> findContextsByIds(Collection<Long> fieldIds) {
        if (fieldIds.isEmpty()) {
            return List.of();
        }
        try {
            // IN em lotes de 1000: a rotina diária pode juntar muitos talhões de uma vez.
            List<Long> ids = List.copyOf(fieldIds);
            List<FieldJpaEntity> fields = new ArrayList<>();
            for (int from = 0; from < ids.size(); from += IN_BATCH) {
                fields.addAll(repository.findAllById(ids.subList(from, Math.min(from + IN_BATCH, ids.size()))));
            }
            return withFarms(fields);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar contexto dos talhoes: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões por ids", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<FieldContext> findContextsByOwner(String userId) {
        try {
            List<FarmContext> farms = farmReader.findByOwner(userId);
            if (farms.isEmpty()) {
                return List.of();
            }
            List<FieldJpaEntity> fields = repository.findByFarmIdIn(farms.stream().map(FarmContext::id).toList());
            return toContexts(fields, farms.stream().collect(Collectors.toMap(FarmContext::id, Function.identity())));
        } catch (DataAccessException e) {
            log.error("Erro ao buscar contexto dos talhoes do usuario: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões do usuário", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<FieldContext> findContextsByOwnerAndIdentification(String userId, String identification) {
        try {
            return withFarms(findOwnedByIdentification(userId, identification));
        } catch (DataAccessException e) {
            log.error("Erro ao buscar contexto dos talhoes pelo nome: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões pelo nome", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findOwnedFieldIds(String userId) {
        try {
            List<Long> farmIds = farmReader.findIdsByOwner(userId);
            return farmIds.isEmpty() ? List.of() : repository.findIdsByFarmIdIn(farmIds);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ids dos talhoes do usuario: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões do usuário", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFieldOwnedBy(Long fieldId, String userId) {
        try {
            return repository.findById(fieldId)
                    .map(field -> farmFinder.findById(field.getFarmId(), userId).isPresent())
                    .orElse(false);
        } catch (DataAccessException e) {
            log.error("Erro ao conferir o dono do talhao: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao conferir o dono do talhão",
                    fieldId, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findFieldIdsByFarmIds(Collection<Long> farmIds) {
        if (farmIds.isEmpty()) {
            return List.of();
        }
        try {
            return repository.findIdsByFarmIdIn(farmIds);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ids dos talhoes das fazendas: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões das fazendas", null, e);
        }
    }

    /** Talhões do usuário (pelas fazendas dele) cuja identificação contém o texto. */
    private List<FieldJpaEntity> findOwnedByIdentification(String userId, String identification) {
        List<Long> farmIds = farmReader.findIdsByOwner(userId);
        return farmIds.isEmpty() ? List.of() : repository.findByFarmIdInAndIdentification(farmIds, identification);
    }

    /** O talhão sem fazenda ativa não entra: era o que a junção interna com a fazenda fazia. */
    private List<FieldContext> withFarms(List<FieldJpaEntity> fields) {
        if (fields.isEmpty()) {
            return List.of();
        }
        List<Long> farmIds = fields.stream().map(FieldJpaEntity::getFarmId).distinct().toList();
        return toContexts(fields,
                farmReader.findByIds(farmIds).stream().collect(Collectors.toMap(FarmContext::id, Function.identity())));
    }

    private static List<FieldContext> toContexts(List<FieldJpaEntity> fields, Map<Long, FarmContext> farms) {
        return fields.stream()
                .filter(f -> farms.containsKey(f.getFarmId()))
                .map(f -> {
                    FarmContext farm = farms.get(f.getFarmId());
                    return new FieldContext(f.getId(), f.getIdentification(), farm.id(), farm.name(), farm.city(),
                            farm.state(), farm.producerName(), farm.userId());
                })
                .toList();
    }
}
