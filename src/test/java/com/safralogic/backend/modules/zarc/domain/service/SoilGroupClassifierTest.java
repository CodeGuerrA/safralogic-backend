package com.safralogic.backend.modules.zarc.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;

class SoilGroupClassifierTest {


    private static SoilTexture texture(String clay, String silt, String sand) {
        return new SoilTexture(clay == null ? null : new BigDecimal(clay), silt == null ? null : new BigDecimal(silt),
                sand == null ? null : new BigDecimal(sand));
    }

    @Test
    @DisplayName("Exemplo oficial da nota do MAPA: areia 26, silte 38, argila 36 dá AD 1,28, classe AD5")
    void byAvailableWater_officialExample_retornaAd5() {
        assertEquals(1.28, SoilGroupClassifier.availableWater(26, 38, 36), 0.005);
        assertEquals(Optional.of(SoilGroup.AD5), SoilGroupClassifier.byAvailableWater(texture("36", "38", "26")));
    }

    @ParameterizedTest(name = "argila {0}% é {1}")
    @CsvSource({ "10,TYPE_1", "14.99,TYPE_1", "15,TYPE_2", "34.99,TYPE_2", "35,TYPE_3", "80,TYPE_3" })
    @DisplayName("Tipos 1 a 3 pelos limites de argila da IN SPA/MAPA nº 2/2021")
    void byClay_clayLimits_retornaTypeCorrespondente(String clay, SoilGroup expected) {
        assertEquals(Optional.of(expected), SoilGroupClassifier.byClay(new BigDecimal(clay)));
    }

    @Test
    @DisplayName("Argila abaixo de 10% não tem tipo no ZARC")
    void byClay_clayAbaixoDe10_retornaVazio() {
        assertTrue(SoilGroupClassifier.byClay(new BigDecimal("9.9")).isEmpty());
    }

    @Test
    @DisplayName("Sem silte e areia só o tipo por argila é possível")
    void classify_apenasClay_retornaSoOType() {
        assertEquals(Set.of(SoilGroup.TYPE_2), SoilGroupClassifier.classify(texture("20", null, null)));
    }

    @Test
    @DisplayName("Com as três frações dá o tipo e a classe AD")
    void classify_comAsTresFractions_retornaTypeEAd() {
        Set<SoilGroup> groups = SoilGroupClassifier.classify(texture("36", "38", "26"));
        assertEquals(Set.of(SoilGroup.TYPE_3, SoilGroup.AD5), groups);
    }

    @Test
    @DisplayName("Frações que não fecham 100% não geram classe AD")
    void byAvailableWater_fractionsSemSomar100_retornaVazio() {
        assertTrue(SoilGroupClassifier.byAvailableWater(texture("36", "38", "10")).isEmpty());
    }

    @ParameterizedTest
    @CsvSource({ "96,false", "97,true", "100,true", "103,true", "104,false" })
    @DisplayName("As frações fecham 100% com 3 pontos de folga para cima e para baixo")
    void fractionsSumToHundred_toleraTresPontos(int sum, boolean closes) {
        // silte 38 e argila 36 fixos: a areia completa a soma pedida
        BigDecimal sand = new BigDecimal(sum - 74);
        assertEquals(closes,
                SoilGroupClassifier.fractionsSumToHundred(sand, new BigDecimal("38"), new BigDecimal("36")));
    }

    @Test
    @DisplayName("Areia muito alta (AD abaixo de 0,34 mm/cm) não tem classe AD")
    void byAvailableWater_veryHighSand_retornaVazio() {
        assertTrue(SoilGroupClassifier.byAvailableWater(texture("2", "3", "95")).isEmpty());
    }

    @Test
    @DisplayName("Textura nula não classifica nada")
    void classify_nullTexture_retornaVazio() {
        assertTrue(SoilGroupClassifier.classify(null).isEmpty());
    }

    @ParameterizedTest(name = "areia {2}, silte {1}, argila {0} é {3}")
    @CsvSource({ "5,5,90,AD1", "10,10,80,AD2", "20,10,70,AD3", "35,15,50,AD4", "60,30,10,AD5", "45,45,10,AD6" })
    @DisplayName("Solos de textura conhecida caem na classe de AD pela equação")
    void byAvailableWater_sampleSoils_retornaAdClassPelaEquation(String clay, String silt, String sand, SoilGroup expected) {
        double ad = SoilGroupClassifier.availableWater(Double.parseDouble(sand), Double.parseDouble(silt),
                Double.parseDouble(clay));
        Optional<SoilGroup> group = SoilGroupClassifier.byAvailableWater(texture(clay, silt, sand));
        // a classe tem de coincidir com as faixas do art. 2º para o AD calculado
        assertEquals(expected, group.orElseThrow(() -> new AssertionError("sem classe para AD " + ad)));
    }

    @Test
    @DisplayName("O tipo por argila usa a argila de 0 a 50 cm (IN 2/2021); as frações da AD, a de 0 a 40 cm")
    void classify_clayDe50cmEDe40cm_usa50NoTypeE40NoAd() {
        // 0-40 cm: argila 36 (tipo 3); 0-50 cm: argila 30 (tipo 2)
        SoilTexture texture = new SoilTexture(new BigDecimal("36"), new BigDecimal("38"), new BigDecimal("26"),
                new BigDecimal("30"));

        assertEquals(Set.of(SoilGroup.TYPE_2, SoilGroup.AD5), SoilGroupClassifier.classify(texture));
    }

    @Test
    @DisplayName("Sem argila de 0 a 50 cm, o tipo cai na argila de 0 a 40 cm")
    void classify_semClayDe50cm_usaClayDe40cmNoType() {
        assertEquals(Set.of(SoilGroup.TYPE_2), SoilGroupClassifier.classify(texture("20", null, null)));
    }

    @ParameterizedTest(name = "argila {0}, silte {1}, areia {2}: não zoneável = {3}")
    @CsvSource({ "9.9,,,true", "5,3,92,true", "2,3,95,true", "36,38,26,false", "20,,,false", "12,40,48,false" })
    @DisplayName("Arenoso demais (argila abaixo de 10% ou AD abaixo de 0,34) não tem tipo nem classe")
    void isNotZonable_tooSandy_retornaTrue(String clay, String silt, String sand, boolean expected) {
        assertEquals(expected, SoilGroupClassifier.isNotZonable(texture(clay, silt, sand)));
    }

    @Test
    @DisplayName("Argila de 12% com muita areia ainda tem classe AD (0,49 mm/cm): é zoneável")
    void isNotZonable_sandyComClayAcimaDe10_retornaFalse() {
        SoilTexture texture = texture("12", "3", "85");

        assertEquals(Optional.of(SoilGroup.AD2), SoilGroupClassifier.byAvailableWater(texture));
        assertEquals(false, SoilGroupClassifier.isNotZonable(texture));
    }

    @Test
    @DisplayName("Textura nula não é 'não zoneável': falta dado")
    void isNotZonable_nullTexture_retornaFalse() {
        assertEquals(false, SoilGroupClassifier.isNotZonable(null));
    }
}
