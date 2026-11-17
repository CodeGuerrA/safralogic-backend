package com.safralogic.backend.modules.zarc.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ZarcCropTest {

    @Test
    @DisplayName("Soja é só soja, com ou sem acento e caixa")
    void resolve_soyComOuSemAccent_retornaSoy() {
        assertEquals(List.of(ZarcCrop.SOYBEAN), ZarcCrop.resolve("  SOJA "));
    }

    @Test
    @DisplayName("Milho sem safra dita traz as duas variantes")
    void resolve_cornSemSeason_retornaAsDuasVariants() {
        assertEquals(List.of(ZarcCrop.CORN_FIRST_CROP, ZarcCrop.CORN_SECOND_CROP), ZarcCrop.resolve("Milho"));
    }

    @Test
    @DisplayName("Milho safrinha e milho 2ª safra são a 2ª safra")
    void resolve_cornSecondCropText_retornaSecondCrop() {
        assertEquals(List.of(ZarcCrop.CORN_SECOND_CROP), ZarcCrop.resolve("Milho safrinha"));
        assertEquals(List.of(ZarcCrop.CORN_SECOND_CROP), ZarcCrop.resolve("Milho 2ª Safra"));
    }

    @Test
    @DisplayName("Feijão da 1ª safra")
    void resolve_beanFirstCrop_retornaFirstCrop() {
        assertEquals(List.of(ZarcCrop.BEAN_FIRST_CROP), ZarcCrop.resolve("Feijão 1ª safra"));
    }

    @Test
    @DisplayName("Café sem variedade traz arábica e canéfora; com a variedade, só ela")
    void resolve_coffeeComOuSemVariety_retornaAsVarieties() {
        assertEquals(List.of(ZarcCrop.COFFEE_ARABICA, ZarcCrop.COFFEE_ROBUSTA), ZarcCrop.resolve("Café"));
        assertEquals(List.of(ZarcCrop.COFFEE_ARABICA), ZarcCrop.resolve("Café arábica"));
        assertEquals(List.of(ZarcCrop.COFFEE_ROBUSTA), ZarcCrop.resolve("Café conilon"));
    }

    @Test
    @DisplayName("Cultura sem zoneamento no sistema não vira outra")
    void resolve_unknownCrop_retornaVazio() {
        assertTrue(ZarcCrop.resolve("Mandioca").isEmpty());
        assertTrue(ZarcCrop.resolve(null).isEmpty());
    }

    @Test
    @DisplayName("fromCode devolve Optional: código da tábua acha a cultura, desconhecido vem vazio")
    void fromCode_knownEUnknownCode_retornaOptionalPreenchidoOuVazio() {
        assertEquals(java.util.Optional.of(ZarcCrop.SOYBEAN), ZarcCrop.fromCode("12016720000011"));
        assertTrue(ZarcCrop.fromCode("99999999999999").isEmpty());
        assertTrue(ZarcCrop.fromCode(null).isEmpty());
    }
}
