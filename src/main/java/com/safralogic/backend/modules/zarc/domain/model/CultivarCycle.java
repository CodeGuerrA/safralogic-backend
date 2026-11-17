package com.safralogic.backend.modules.zarc.domain.model;

import java.util.Map;

/**
 * Rótulo do Cod_Ciclo da Tábua de Risco. O dicionário de dados do MAPA lista 13 perene, 19 semiperene e os grupos
 * 20 (I), 21 (II), 22 (III), 24 (IV), 25 (V) e 26 (VI): não existe o código 23, então o rótulo vem de um mapa
 * explícito, nunca de conta sobre o código.
 * Fonte: dicionário de dados da Tábua de Risco 2026 (dados.agricultura.gov.br), coluna Cod_Ciclo.
 */
public final class CultivarCycle {

    private static final Map<Integer, String> LABELS = Map.of(
            13, "Perene",
            19, "Semiperene",
            20, "Grupo I",
            21, "Grupo II",
            22, "Grupo III",
            24, "Grupo IV",
            25, "Grupo V",
            26, "Grupo VI");

    private CultivarCycle() {
    }

    /** Código que o dicionário não lista (a tábua pode ganhar ciclos novos) vira "Ciclo N", sem derrubar a leitura. */
    public static String label(int code) {
        return LABELS.getOrDefault(code, "Ciclo " + code);
    }
}
