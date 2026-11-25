package com.safralogic.backend.modules.farm.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

@Component
@Mapper(componentModel = "spring")
public interface FarmDetailsMapper {

    /** A quantidade de talhões vem do módulo de talhões (porta do módulo), não da entidade. */
    FarmResponseDetails toDetails(FarmJpaEntity entity, Integer fieldCount);

}
