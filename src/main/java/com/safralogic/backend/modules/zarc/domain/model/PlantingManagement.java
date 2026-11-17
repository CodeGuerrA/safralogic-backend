package com.safralogic.backend.modules.zarc.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Manejo de plantio da Tábua de Risco (Cod_Outros_Manejos do dicionário de dados do MAPA): 1 Sequeiro, 2 Irrigado.
 * O 3 (irrigado com controle de geada) não existe em nenhuma cultura do sistema e não é importado por ora. Os nomes
 * são os do próprio MAPA, que também são os valores da API.
 */
public enum PlantingManagement {
    SEQUEIRO(1),
    IRRIGADO(2);

    private final int code;

    PlantingManagement(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static Optional<PlantingManagement> fromCode(int code) {
        return Arrays.stream(values()).filter(management -> management.code == code).findFirst();
    }

    /** O nome da API, sem diferenciar caixa; vazio se desconhecido. */
    public static Optional<PlantingManagement> fromName(String name) {
        return Arrays.stream(values()).filter(management -> management.name().equalsIgnoreCase(name == null ? "" : name.trim()))
                .findFirst();
    }
}
