package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.converter;

import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Grava o unidade da matéria orgânica pelo nome sem deixar o Hibernate gerar CHECK na DDL: com
 * ddl-auto=update a constraint nunca é recriada e um valor novo no enum quebraria o insert.
 * Mesmo padrão do ConsistencyStatusConverter.
 */
@Converter
public class OrganicMatterUnitConverter implements AttributeConverter<OrganicMatterUnit, String> {

    @Override
    public String convertToDatabaseColumn(OrganicMatterUnit value) {
        return value == null ? null : value.name();
    }

    @Override
    public OrganicMatterUnit convertToEntityAttribute(String name) {
        return name == null ? null : OrganicMatterUnit.valueOf(name);
    }
}
