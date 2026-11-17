package com.safralogic.backend.modules.zarc.infrastructure.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ZarcSafraSelectionTest {

    private static final String PERENNIAL = "Tábua de risco - Perene, Olerícola e Sem Safra";

    private static String safra(String years) {
        return "Tábua de risco - Safra " + years;
    }

    @Test
    @DisplayName("Pega as 2 safras mais novas pelo nome, da mais nova para a mais antiga, e a de perenes por último")
    void select_variasSeasons_pegaAsDuasNewestEAPerennial() {
        List<String> names = List.of(safra("2016/2017"), safra("2026/2027"), PERENNIAL, safra("2025/2026"),
                safra("2024/2025"));

        assertEquals(List.of("2026/2027", "2025/2026", "PERENE"), ZarcSafraSelection.select(names));
    }

    @Test
    @DisplayName("A ordem vem do nome e não da ordem do catálogo")
    void select_catalogOrder_ordenaPeloName() {
        assertEquals(List.of("2026/2027", "2025/2026"),
                ZarcSafraSelection.select(List.of(safra("2025/2026"), safra("2026/2027"))));
    }

    @Test
    @DisplayName("Nome fora do padrão e ano inválido (segundo ano diferente do primeiro mais 1) são ignorados")
    void select_malformedNames_ignora() {
        List<String> names = List.of("Dicionário de dados", "Tábua de risco - Safra 2030", safra("2027/2029"),
                safra("2028/2027"), safra("2026/2027"), safra("2025/2026"), "Safra sem ano");

        assertEquals(List.of("2026/2027", "2025/2026"), ZarcSafraSelection.select(names));
    }

    @Test
    @DisplayName("Só uma safra reconhecível: seleciona só ela")
    void select_apenasUmaSeason_selecionaSoEla() {
        assertEquals(List.of("2026/2027", "PERENE"), ZarcSafraSelection.select(List.of(safra("2026/2027"), PERENNIAL)));
    }

    @Test
    @DisplayName("Nenhuma safra de ano, mesmo com perenes: erro, para a limpeza nunca ver uma seleção só de perenes")
    void select_semYearlySeason_lancaException() {
        assertThrows(ZarcSourceFormatException.class, () -> ZarcSafraSelection.select(List.of()));
        assertThrows(ZarcSourceFormatException.class, () -> ZarcSafraSelection.select(List.of(PERENNIAL)));
        assertThrows(ZarcSourceFormatException.class, () -> ZarcSafraSelection.select(List.of(safra("2027/2029"))));
    }

    @Test
    @DisplayName("Sem o recurso de perenes, a seleção não o inventa")
    void select_semPerennial_naoInventaOResource() {
        assertEquals(List.of("2026/2027", "2025/2026"),
                ZarcSafraSelection.select(List.of(safra("2026/2027"), safra("2025/2026"))));
    }
}
