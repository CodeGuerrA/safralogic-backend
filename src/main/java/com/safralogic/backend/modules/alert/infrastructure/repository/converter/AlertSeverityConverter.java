package com.safralogic.backend.modules.alert.infrastructure.repository.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;

/**
 * Grava pelo nome, como o @Enumerated(STRING) faria, mas sem deixar o Hibernate gerar CHECK (... IN (...)) na
 * DDL: com ddl-auto=update a constraint nunca é recriada, e cada valor novo do enum passaria a violar o banco
 * existente (mesmo molde do ReportStatusConverter). Quem valida o valor é o próprio enum, na leitura.
 */
@Converter
public class AlertSeverityConverter implements AttributeConverter<AlertSeverity, String> {

    @Override
    public String convertToDatabaseColumn(AlertSeverity value) {
        return value == null ? null : value.name();
    }

    @Override
    public AlertSeverity convertToEntityAttribute(String name) {
        return name == null ? null : AlertSeverity.valueOf(name);
    }
}
