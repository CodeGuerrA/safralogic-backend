package com.safralogic.backend.modules.reports.domain.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Tipo do relatório, que determina qual seção o PDF recebe.
 *
 * Os valores de transporte ("visit", "management", "full-season") são os que a
 * tela já usa no select e nos filtros do histórico; mantê-los evita uma migração
 * de dados só para trocar rótulo. O nome da constante segue o domínio, em inglês.
 */
public enum ReportType {

    VISIT("visit"),
    MANAGEMENT("management"),
    FULL_SEASON("full-season");

    private final String wireValue;

    ReportType(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String getWireValue() {
        return wireValue;
    }

    /**
     * Aceita tanto o valor de transporte ("full-season") quanto o nome da
     * constante ("FULL_SEASON"), porque as duas formas circulam: a primeira vem
     * do select da tela, a segunda de quem consome a API direto.
     */
    @JsonCreator
    public static ReportType fromValue(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        for (ReportType type : values()) {
            if (type.wireValue.equalsIgnoreCase(normalized) || type.name().equalsIgnoreCase(normalized)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Tipo de relatório desconhecido: " + value);
    }
}
