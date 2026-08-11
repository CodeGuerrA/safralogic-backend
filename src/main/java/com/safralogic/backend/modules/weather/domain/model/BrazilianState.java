package com.safralogic.backend.modules.weather.domain.model;

import java.util.Arrays;
import java.util.Optional;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Unidades federativas com o nome por extenso.
 *
 * Necessário porque a fazenda guarda a sigla ("MG") e o geocoding responde com
 * o nome completo ("Minas Gerais"). Sem essa tradução não há como desempatar
 * cidades de mesmo nome em estados diferentes.
 */
@Getter
@RequiredArgsConstructor
public enum BrazilianState {
    AC("Acre"), AL("Alagoas"), AP("Amapá"), AM("Amazonas"),
    BA("Bahia"), CE("Ceará"), DF("Distrito Federal"), ES("Espírito Santo"),
    GO("Goiás"), MA("Maranhão"), MT("Mato Grosso"), MS("Mato Grosso do Sul"),
    MG("Minas Gerais"), PA("Pará"), PB("Paraíba"), PR("Paraná"),
    PE("Pernambuco"), PI("Piauí"), RJ("Rio de Janeiro"), RN("Rio Grande do Norte"),
    RS("Rio Grande do Sul"), RO("Rondônia"), RR("Roraima"), SC("Santa Catarina"),
    SP("São Paulo"), SE("Sergipe"), TO("Tocantins");

    private final String fullName;

    /** Aceita tanto a sigla ("MG") quanto o nome por extenso ("Minas Gerais"). */
    public static Optional<BrazilianState> parse(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String normalized = value.trim();
        return Arrays.stream(values())
                .filter(state -> state.name().equalsIgnoreCase(normalized)
                        || state.fullName.equalsIgnoreCase(normalized))
                .findFirst();
    }
}
