package com.safralogic.backend.modules.farm.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

@Mapper(componentModel = "spring")
public interface FarmDetailsMapper {

    FarmResponseDetails toDetails(FarmJpaEntity entity);

}
