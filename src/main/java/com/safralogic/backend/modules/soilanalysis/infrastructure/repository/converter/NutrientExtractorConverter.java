package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.converter;

import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Grava o extrator do P ou do K pelo nome sem deixar o Hibernate gerar CHECK na DDL: com
 * ddl-auto=update a constraint nunca é recriada e um valor novo no enum quebraria o insert.
 * Mesmo padrão do ConsistencyStatusConverter.
 */
@Converter
public class NutrientExtractorConverter implements AttributeConverter<NutrientExtractor, String> {

    @Override
    public String convertToDatabaseColumn(NutrientExtractor value) {
        return value == null ? null : value.name();
    }

    @Override
    public NutrientExtractor convertToEntityAttribute(String name) {
        return name == null ? null : NutrientExtractor.valueOf(name);
    }
}
