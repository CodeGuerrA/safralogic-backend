package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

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
        } catch (Exception e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: createdBy={}", cycle.getCreatedBy());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar ciclo no banco: erro={}", e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_CREATE_FAILED,
                    "Erro ao salvar ciclo", e);
        }
    }
}
