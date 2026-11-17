package com.safralogic.backend.modules.zarc.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CultivarCycleTest {

    @ParameterizedTest(name = "Cod_Ciclo {0} é {1}")
    @CsvSource({ "13,Perene", "19,Semiperene", "20,Grupo I", "21,Grupo II", "22,Grupo III", "24,Grupo IV",
            "25,Grupo V", "26,Grupo VI" })
    @DisplayName("Rótulos do Cod_Ciclo conforme o dicionário de dados do MAPA (o 23 não existe)")
    void label_officialCode_retornaLabelDoDicionarioDoMapa(int code, String expected) {
        assertEquals(expected, CultivarCycle.label(code));
    }

    @ParameterizedTest(name = "Cod_Ciclo {0} desconhecido vira rótulo neutro")
    @CsvSource({ "23,Ciclo 23", "27,Ciclo 27", "99,Ciclo 99", "0,Ciclo 0" })
    @DisplayName("Código fora do dicionário não derruba: rótulo neutro com o código")
    void label_unknownCode_retornaLabelNeutroSemLancar(int code, String expected) {
        assertEquals(expected, CultivarCycle.label(code));
    }
}
