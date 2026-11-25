package com.safralogic.backend.modules.reports.api.dto;

import org.springframework.boot.jackson.JacksonMixin;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * Contrato JSON do {@link ReportType} na borda da API, para o enum do domínio não conhecer o Jackson.
 * O Spring Boot acha as classes {@code @JacksonMixin} sozinho e as registra no {@code JsonMapper} (Jackson 3).
 *
 * Escreve o valor de transporte ("visit", "management", "full-season"). Na leitura, aceita o valor de
 * transporte e o nome da constante ("FULL_SEASON"), via {@link ReportType#fromValue(String)}, que também
 * decide o nulo e o erro de valor desconhecido.
 */
@JacksonMixin(ReportType.class)
abstract class ReportTypeJsonMixin {

    @JsonValue
    abstract String getWireValue();

    @JsonCreator
    static ReportType fromValue(String value) {
        throw new UnsupportedOperationException("Só declara a anotação; vale o corpo do ReportType");
    }
}
