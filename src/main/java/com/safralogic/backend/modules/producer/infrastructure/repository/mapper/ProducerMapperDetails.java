package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

@Mapper(componentModel = "spring")
public interface ProducerMapperDetails {

    ProducerResponseDetails toDetails(ProducerJpaEntity entity);

}
