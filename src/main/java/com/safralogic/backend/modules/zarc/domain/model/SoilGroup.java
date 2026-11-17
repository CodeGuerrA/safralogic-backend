package com.safralogic.backend.modules.zarc.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Grupo de solo do ZARC, com o Cod_Solo da Tábua de Risco. Há dois sistemas na mesma tábua:
 * os tipos 1 a 3, por teor de argila (IN SPA/MAPA nº 2/2021), que algodão, arroz e café ainda usam; e as classes
 * AD1 a AD6, por água disponível (IN SPA/MAPA nº 1/2022), que soja, milho, feijão e trigo usam na safra 2026/2027.
 */
public enum SoilGroup {
    TYPE_1(1, "Solo tipo 1 (arenoso)"),
    TYPE_2(2, "Solo tipo 2 (textura média)"),
    TYPE_3(3, "Solo tipo 3 (argiloso)"),
    AD1(11, "AD1"),
    AD2(12, "AD2"),
    AD3(13, "AD3"),
    AD4(14, "AD4"),
    AD5(15, "AD5"),
    AD6(16, "AD6");

    private final int code;
    private final String label;

    SoilGroup(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static Optional<SoilGroup> fromCode(int code) {
        return Arrays.stream(values()).filter(group -> group.code == code).findFirst();
    }
}
