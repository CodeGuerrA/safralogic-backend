package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleDeletePort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CyclePersistenceAdapter implements CycleSavePort, CycleDeletePort {

    private final CycleRepository repository;
    private final CyclePersistenceMapper mapper;

    @Override
    @Transactional
    public Cycle save(Cycle cycle) {
        log.debug("Persistindo ciclo: fieldId={}, name={}", cycle.getFieldId(), cycle.getName());
        try {
            CycleJpaEntity entity = mapper.toJpaEntity(cycle);
            CycleJpaEntity saved = repository.save(entity);
            return mapper.toDomainEntity(saved);
        } catch (Exception e) {
            log.error("Erro ao salvar ciclo no banco: erro={}", e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao salvar ciclo", e);
        }
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        log.debug("Deletando ciclo: id={}", id);
        try {
            repository.deleteById(id);
        } catch (Exception e) {
            log.error("Erro ao deletar ciclo no banco: id={}, erro={}", id, e.getMessage(), e);
            throw new CycleBusinessException(CycleErrorCode.CYCLE_PERSISTENCE_ERROR,
                    "Erro ao deletar ciclo", e);
        }
    }
}
