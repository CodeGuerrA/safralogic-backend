package com.safralogic.backend.modules.zarc.domain.model;

import java.util.Objects;

/**
 * O que o técnico decidiu uma vez para o talhão e vale em toda janela dele: o manejo (sequeiro ou irrigado) e o
 * nível de manejo NM1 a NM4. {@code managementLevel} nulo deixa a janela assumir o menor que a tábua tem.
 */
public record ZarcFieldProfile(PlantingManagement management, Integer managementLevel) {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 4;

    public ZarcFieldProfile {
        Objects.requireNonNull(management, "O manejo do perfil ZARC é obrigatório");
        if (managementLevel != null && !isValidLevel(managementLevel)) {
            throw new IllegalArgumentException("Nível de manejo do ZARC fora de 1 a 4: " + managementLevel);
        }
    }

    /** Nulo vale (o nível é opcional); com valor, só de 1 a 4. */
    public static boolean isValidLevel(Integer level) {
        return level == null || (level >= MIN_LEVEL && level <= MAX_LEVEL);
    }
}
