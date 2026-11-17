package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanWriter;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** O plano de plantio da safra no banco (JPA): upsert por safra, idempotente. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ZarcCyclePlanJpaAdapter implements ZarcCyclePlanReader, ZarcCyclePlanWriter {

    private final ZarcCyclePlanRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<ZarcCyclePlan> findByCycleId(Long cycleId) {
        return repository.findById(cycleId)
                .map(entity -> new ZarcCyclePlan(entity.getCultivarCycleCode(), entity.getPlannedPlantingDate()));
    }

    @Override
    @Transactional
    public void save(Long cycleId, ZarcCyclePlan plan, String userId) {
        ZarcCyclePlanJpaEntity entity = repository.findById(cycleId).orElseGet(ZarcCyclePlanJpaEntity::new);
        entity.setCycleId(cycleId);
        entity.setCultivarCycleCode((short) plan.cultivarCycleCode());
        entity.setPlannedPlantingDate(plan.plannedPlantingDate());
        entity.setUpdatedAt(BrazilDateTime.nowDateTime());
        entity.setUpdatedBy(userId);
        repository.save(entity);
        log.info("context=ZarcCyclePlanJpaAdapter, action=save, cycleId={}", cycleId);
    }
}
