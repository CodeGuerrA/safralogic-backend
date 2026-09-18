package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * Grava o método pelo nome, como o @Enumerated(STRING) fazia, mas sem deixar
 * o Hibernate gerar CHECK (method IN (...)) na DDL: com ddl-auto=update a
 * constraint nunca é recriada, e cada método novo no enum passava a violar o
 * banco existente. Quem valida o valor é o próprio enum, na leitura.
 */
@Converter
public class AgronomicMethodConverter implements AttributeConverter<AgronomicMethod, String> {

    @Override
    public String convertToDatabaseColumn(AgronomicMethod method) {
        return method == null ? null : method.name();
    }

    @Override
    public AgronomicMethod convertToEntityAttribute(String name) {
        return name == null ? null : AgronomicMethod.valueOf(name);
    }
}
