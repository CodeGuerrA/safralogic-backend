package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CyclePersistenceAdapter implements CycleSavePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_cycles_created_by_client_request";
    /** Índice único parcial criado por docs/sql/2026-11-cycle-one-active-per-field.sql. */
    private static final String ONE_ACTIVE_PER_FIELD_INDEX = "uk_cycles_one_active_per_field";

    private final CycleRepository repository;
    private final CyclePersistenceMapper mapper;

    @Override
    @Transactional
    public Cycle save(Cycle cycle) {
        log.debug("Persistindo ciclo: fieldId={}, name={}", cycle.getFieldId(), cycle.getName());
        try {
            CycleJpaEntity entity = mapper.toJpaEntity(cycle);
            CycleJpaEntity saved = repository.saveAndFlush(entity); // a constraint estoura aqui, dentro do try
            return mapper.toDomainEntity(saved);
        } catch (CycleBusinessException e) {
            throw e;
        } catch (ObjectOptimisticLockingFailureException e) {
            // A safra não é excluída, então versão velha só pode ser outra gravação no meio: conflito, não "não encontrada".
            log.info("Safra alterada por outra requisição durante a gravação: cycleId={}", cycle.getId());
            throw new CycleBusinessException(CycleErrorCode.CYCLE_CONCURRENT_MODIFICATION,
                    "Safra alterada por outra requisição: id=" + cycle.getId(), e);
        } catch (Exception e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: createdBy={}", cycle.getCreatedBy());
                throw new DuplicateClientRequestException(e);
            }
            if (ClientRequestConstraints.violates(e, ONE_ACTIVE_PER_FIELD_INDEX)) {
                // Duas criações simultâneas passaram juntas pela conferência do serviço: o banco barrou a segunda.
                log.info("Segunda safra ativa barrada pelo índice único: fieldId={}", cycle.getFieldId());
                throw new CycleBusinessException(CycleErrorCode.CYCLE_ACTIVE_ALREADY_EXISTS,
                        "Já existe ciclo ativo para o talhão: fieldId=" + cycle.getFieldId(), e);
            }
            log.error("Erro ao salvar ciclo no banco: erro={}", e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_CREATE_FAILED,
                    "Erro ao salvar ciclo", e);
        }
    }
}
