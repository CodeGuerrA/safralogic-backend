package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

@Mapper(componentModel = "spring")
public interface ProducerMapper {

    ProducerResponse toDetails(ProducerJpaEntity entity);

}
