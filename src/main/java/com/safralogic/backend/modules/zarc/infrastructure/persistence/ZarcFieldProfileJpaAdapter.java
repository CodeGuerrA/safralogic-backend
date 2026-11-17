package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.port.ZarcFieldProfileReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcFieldProfileWriter;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** O perfil ZARC do talhão no banco (JPA): upsert por talhão, idempotente. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ZarcFieldProfileJpaAdapter implements ZarcFieldProfileReader, ZarcFieldProfileWriter {

    private final ZarcFieldProfileRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<ZarcFieldProfile> findByFieldId(Long fieldId) {
        return repository.findById(fieldId).map(this::toDomain);
    }

    @Override
    @Transactional
    public void save(Long fieldId, ZarcFieldProfile profile, String userId) {
        ZarcFieldProfileJpaEntity entity = repository.findById(fieldId).orElseGet(ZarcFieldProfileJpaEntity::new);
        entity.setFieldId(fieldId);
        entity.setManagementCode((short) profile.management().code());
        entity.setManagementLevel(profile.managementLevel() == null ? null : profile.managementLevel().shortValue());
        entity.setSoilCode(profile.soilGroup() == null ? null : (short) profile.soilGroup().code());
        entity.setUpdatedAt(BrazilDateTime.nowDateTime());
        entity.setUpdatedBy(userId);
        repository.save(entity);
        log.info("context=ZarcFieldProfileJpaAdapter, action=save, fieldId={}", fieldId);
    }

    private ZarcFieldProfile toDomain(ZarcFieldProfileJpaEntity entity) {
        PlantingManagement management = PlantingManagement.fromCode(entity.getManagementCode())
                .orElseThrow(() -> new IllegalStateException(
                        "Manejo desconhecido no perfil ZARC do talhão " + entity.getFieldId()));
        SoilGroup soilGroup = entity.getSoilCode() == null ? null : SoilGroup.fromCode(entity.getSoilCode())
                .orElseThrow(() -> new IllegalStateException(
                        "Grupo de solo desconhecido no perfil ZARC do talhão " + entity.getFieldId()));
        return new ZarcFieldProfile(management,
                entity.getManagementLevel() == null ? null : entity.getManagementLevel().intValue(), soilGroup);
    }
}
