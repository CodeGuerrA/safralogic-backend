package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.application.service.DocumentHashingUtil;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

@Component
@Mapper(componentModel = "spring", imports = DocumentHashingUtil.class)
public interface ProducerMapperDetails {

    @Mapping(target = "document", expression = "java(DocumentHashingUtil.mask(entity.getDocumentType()))")
    ProducerResponseDetails toDetails(ProducerJpaEntity entity);
}
