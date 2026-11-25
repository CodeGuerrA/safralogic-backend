package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.domain.port.FarmIdsByOwnerReader;
import com.safralogic.backend.modules.farm.domain.port.FarmOwnershipReader;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldIdsByFarmsReader;
import com.safralogic.backend.modules.field.domain.port.FieldOwnershipReader;
import com.safralogic.backend.modules.field.domain.port.OwnedFieldIdsReader;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA para quem está fora do módulo e só precisa de ids ou de um "sim/não" sobre talhões
 * (operação, safra, visita e a trava de exclusão da fazenda): o dono de um talhão é o da fazenda, que mora em
 * outro módulo, então o dono vem das portas do módulo de fazendas, no lugar da junção que a associação JPA
 * fazia. Esta é a fonte da regra "o dono do talhão é o dono da fazenda"; o feed de sincronização repete a
 * mesma regra em SQL (ver {@code SyncFeedSource}) e o teste de acesso cruzado prova que as duas batem.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FieldOwnershipAdapter implements OwnedFieldIdsReader, FieldOwnershipReader, FieldIdsByFarmsReader {

    private final FieldRepository repository;
    private final FarmIdsByOwnerReader farmIdsByOwner;
    private final FarmOwnershipReader farmOwnership;

    @Override
    public List<Long> findOwnedFieldIds(String userId) {
        try {
            List<Long> farmIds = farmIdsByOwner.findIdsByOwner(userId);
            return farmIds.isEmpty() ? List.of() : repository.findIdsByFarmIdIn(farmIds);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar ids dos talhoes do usuario: erro={}", e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao buscar talhões do usuário", null, e);
        }
    }

    @Override
    public boolean isFieldOwnedBy(Long fieldId, String userId) {
        try {
            return repository.findById(fieldId)
                    .map(field -> farmOwnership.isFarmOwnedBy(field.getFarmId(), userId))
                    .orElse(false);
        } catch (DataAccessException e) {
            log.error("Erro ao conferir o dono do talhao: fieldId={}, erro={}", fieldId, e.getMessage(), e);
            throw new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "Erro ao conferir o dono do talhão",
                    fieldId, e);
        }
    }

    @Override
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
}
