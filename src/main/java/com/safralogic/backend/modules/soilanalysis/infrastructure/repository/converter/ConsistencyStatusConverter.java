package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

/**
 * Grava o status pelo nome, como o @Enumerated(STRING) fazia, mas sem deixar o
 * Hibernate gerar CHECK (consistency_status IN (...)) na DDL: com
 * ddl-auto=update a constraint nunca é recriada, e o OUT_OF_RANGE violaria o
 * banco existente. Mesmo padrão do AgronomicMethodConverter.
 */
@Converter
public class ConsistencyStatusConverter implements AttributeConverter<ConsistencyStatus, String> {

    @Override
    public String convertToDatabaseColumn(ConsistencyStatus status) {
        return status == null ? null : status.name();
    }

    @Override
    public ConsistencyStatus convertToEntityAttribute(String name) {
        return name == null ? null : ConsistencyStatus.valueOf(name);
    }
}
