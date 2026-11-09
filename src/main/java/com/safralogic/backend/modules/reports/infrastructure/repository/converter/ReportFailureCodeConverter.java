package com.safralogic.backend.modules.reports.infrastructure.repository.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;

/**
 * Grava pelo nome, como o @Enumerated(STRING) faria, mas sem deixar o Hibernate gerar CHECK (... IN (...)) na
 * DDL: com ddl-auto=update a constraint nunca é recriada, e cada valor novo do enum passaria a violar o banco
 * existente (memória hibernate-check-de-enum). Quem valida o valor é o próprio enum, na leitura.
 */
@Converter
public class ReportFailureCodeConverter implements AttributeConverter<ReportFailureCode, String> {

    @Override
    public String convertToDatabaseColumn(ReportFailureCode code) {
        return code == null ? null : code.name();
    }

    @Override
    public ReportFailureCode convertToEntityAttribute(String name) {
        return name == null ? null : ReportFailureCode.valueOf(name);
    }
}
