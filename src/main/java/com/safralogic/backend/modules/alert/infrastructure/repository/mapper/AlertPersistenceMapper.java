package com.safralogic.backend.modules.alert.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.infrastructure.repository.entity.AlertJpaEntity;

@Mapper(componentModel = "spring")
public interface AlertPersistenceMapper {

    AlertJpaEntity toJpaEntity(Alert alert);

    Alert toDomainEntity(AlertJpaEntity entity);
}
