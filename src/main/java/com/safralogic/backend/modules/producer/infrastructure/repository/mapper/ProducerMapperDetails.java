package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

@Component
@Mapper(componentModel = "spring")
public interface ProducerMapperDetails {

    @Mapping(target = "document", expression = "java(maskDocument(entity.getDocumentType()))")
    ProducerResponseDetails toDetails(ProducerJpaEntity entity);

    default String maskDocument(DocumentType documentType) {
        return documentType == DocumentType.CPF ? "***.***.***-**" : "**.***.***/****..**";
    }
}
