package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.PrintedContent;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretationRequest;

/**
 * Oráculo: as tabelas dos manuais, lidas na página (INT-01, 30/09). Cada caso cita a tabela.
 * Teor em cmolc/dm3, como a camada guarda; o impresso entra só quando o teste é sobre ele.
 */
class SoilInterpretationServiceTest {

    private final SoilInterpretationService service = new SoilInterpretationService(new SoilFertilityIndicesCalculator());

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    /** Camada de 0 cm, sem Na; o resto como o teste pedir. */
    private static SoilInterpretationRequest layer(SoilRegion region, String crop, String ca, String mg, String k,
            String al, String hAl) {
        return new SoilInterpretationRequest(region, 0, crop, d(ca), d(mg), d(k), null, d(al), d(hAl), Map.of());
    }

    private AttributeInterpretation interpret(SoilInterpretationRequest request, InterpretedAttribute attribute) {
        SoilInterpretation result = service.interpret(request);
        return result.attributes().stream().filter(a -> a.attribute() == attribute).findFirst().orElseThrow();
    }

    @Nested
    class Cerrado {

        @ParameterizedTest(name = "Ca {0} cmolc → {1} (Anexo 6, Tabela 3)")
        @CsvSource({ "1.49, Baixo", "1.5, Adequado", "7.0, Adequado", "7.01, Alto" })
        void calciumFromTable3(String calcium, String expected) {
            AttributeInterpretation ca = interpret(layer(SoilRegion.CERRADO, "Soja", calcium, "1", "0.2", null, "3"),
                    InterpretedAttribute.CALCIUM);
            assertThat(ca.className()).isEqualTo(expected);
            assertThat(ca.unit()).isEqualTo(InterpretationUnit.CMOLC_DM3);
            assertThat(ca.scale()).containsExactly("Baixo", "Adequado", "Alto");
            assertThat(ca.source()).contains("Sousa & Lobato").contains("Tabela 3");
            assertThat(service.interpret(layer(SoilRegion.CERRADO, "Soja", calcium, "1", "0.2", null, "3")).manual())
                    .isEqualTo("Cerrado: correção do solo e adubação, 2ª ed. (Sousa & Lobato, eds.; Embrapa "
                            + "Informação Tecnológica, 2004)");
        }

        @ParameterizedTest(name = "Mg {0} cmolc → {1} (Anexo 6, Tabela 3)")
        @CsvSource({ "0.49, Baixo", "0.5, Adequado", "2.0, Adequado", "2.01, Alto" })
        void magnesiumFromTable3(String magnesium, String expected) {
            assertThat(interpret(layer(SoilRegion.CERRADO, "Soja", "2", magnesium, "0.2", null, "3"),
                    InterpretedAttribute.MAGNESIUM).className()).isEqualTo(expected);
        }

        @Test
        void calciumBelowTwentyCentimetersUsesTable4() {
            SoilInterpretationRequest subsoil = new SoilInterpretationRequest(SoilRegion.CERRADO, 20, "Soja",
                    d("0.3"), d("0.2"), d("0.1"), null, d("0.5"), d("3"), Map.of());

            AttributeInterpretation ca = interpret(subsoil, InterpretedAttribute.CALCIUM);
            assertThat(ca.className()).isEqualTo("Baixo");
            assertThat(ca.scale()).containsExactly("Muito baixo", "Baixo", "Adequado");
            assertThat(ca.source()).contains("Tabela 4");
            // Mg só tem tabela para a camada de 0 a 20 cm.
            AttributeInterpretation mg = interpret(subsoil, InterpretedAttribute.MAGNESIUM);
            assertThat(mg.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(mg.reason()).contains("20 cm");
        }

        @Test
        void potassiumWithCecBelowFourUsesTheLowerColumnOfTable12() {
            // T = 0,5 + 0,2 + 0,0409 + 2,0 = 2,74 < 4. K impresso: 16 mg/dm3 → Médio (16 a 30).
            SoilInterpretationRequest request = new SoilInterpretationRequest(SoilRegion.CERRADO, 0, "Soja",
                    d("0.5"), d("0.2"), d("0.0409"), null, null, d("2.0"),
                    Map.of(InterpretedAttribute.POTASSIUM, new PrintedContent(d("16"), InterpretationUnit.MG_DM3)));

            AttributeInterpretation k = interpret(request, InterpretedAttribute.POTASSIUM);
            assertThat(k.className()).isEqualTo("Médio");
            assertThat(k.value()).isEqualByComparingTo("16");
            assertThat(k.unit()).isEqualTo(InterpretationUnit.MG_DM3);
            assertThat(k.assumptions()).anyMatch(text -> text.contains("Mehlich-1"));
        }

        @Test
        void potassiumUsesThePrintedNumberNotTheRoundTripFromCmolc() {
            // 15 mg/dm3 guardado como 0,0384 cmolc volta como 15,01 mg: seria Médio. O impresso é Baixo.
            SoilInterpretationRequest request = new SoilInterpretationRequest(SoilRegion.CERRADO, 0, "Soja",
                    d("0.5"), d("0.2"), d("0.0384"), null, null, d("2.0"),
                    Map.of(InterpretedAttribute.POTASSIUM, new PrintedContent(d("15"), InterpretationUnit.MG_DM3)));

            assertThat(interpret(request, InterpretedAttribute.POTASSIUM).className()).isEqualTo("Baixo");
        }

        @ParameterizedTest(name = "K {0} cmolc (CTC ≥ 4) → {1} (Anexo 6, Tabela 12)")
        @CsvSource({ "0.0639, Baixo", "0.0640, Médio", "0.2, Adequado", "0.21, Alto" })
        void potassiumConvertedFromCmolcWhenTheReportDidNotPrintMilligrams(String potassium, String expected) {
            // 0,0639 x 391 = 24,98 (≤ 25); 0,0640 x 391 = 25,02; 0,2 → 78,2; 0,21 → 82,1. T = 3 + 1 + K + 3 > 4.
            AttributeInterpretation k = interpret(layer(SoilRegion.CERRADO, "Soja", "3", "1", potassium, null, "3"),
                    InterpretedAttribute.POTASSIUM);
            assertThat(k.className()).isEqualTo(expected);
            assertThat(k.assumptions()).anyMatch(text -> text.contains("391"));
        }

        @ParameterizedTest(name = "V% {0} → {1} (Anexo 6, Tabela 9)")
        @CsvSource({
                // V% = SB / T; H+Al ajustado para dar o V% do caso.
                "2, 8, Baixo", // V = 20,0
                "2.1, 7.9, Médio", // V = 21,0
                "6, 4, Adequado", // V = 60,0
                "7, 3, Alto", // V = 70,0
                "7.1, 2.9, Muito alto" // V = 71,0
        })
        void baseSaturationFromTable9(String calcium, String potentialAcidity, String expected) {
            assertThat(interpret(layer(SoilRegion.CERRADO, "Soja", calcium, "0", "0", null, potentialAcidity),
                    InterpretedAttribute.BASE_SATURATION).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "m% {0} → {1} (Anexo 6, Tabela 5)")
        @CsvSource({ "0.19, Baixa", "0.2, Alta", "0.6, Alta", "0.61, Muito alta" })
        void aluminumSaturationFromTable5(String aluminum, String expected) {
            // SB + Al = 1, então m% = 100 x Al.
            String bases = new BigDecimal("1").subtract(new BigDecimal(aluminum)).toPlainString();
            AttributeInterpretation m = interpret(layer(SoilRegion.CERRADO, "Soja", bases, "0", "0", aluminum, "4"),
                    InterpretedAttribute.ALUMINUM_SATURATION);
            assertThat(m.className()).isEqualTo(expected);
        }

        @Test
        void aluminumSaturationAlsoAppliesBelowTwentyCentimeters() {
            SoilInterpretationRequest subsoil = new SoilInterpretationRequest(SoilRegion.CERRADO, 20, "Soja",
                    d("0.5"), d("0.3"), d("0.2"), null, d("1"), d("5"), Map.of());
            // m = 1 / (1 + 1) = 50 % → Alta.
            assertThat(interpret(subsoil, InterpretedAttribute.ALUMINUM_SATURATION).className()).isEqualTo("Alta");
        }
    }

    @Nested
    class MinasGerais {

        @ParameterizedTest(name = "Ca {0} cmolc → {1} (Quadro 5.2)")
        @CsvSource({ "0.40, Muito baixo", "0.41, Baixo", "1.20, Baixo", "1.21, Médio", "2.40, Médio",
                "2.41, Bom", "4.00, Bom", "4.01, Muito bom" })
        void calciumFromTable52(String calcium, String expected) {
            assertThat(interpret(layer(SoilRegion.MINAS_GERAIS, "Café", calcium, "1", "0.2", null, "3"),
                    InterpretedAttribute.CALCIUM).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "Mg {0} cmolc → {1} (Quadro 5.2)")
        @CsvSource({ "0.15, Muito baixo", "0.16, Baixo", "0.45, Baixo", "0.46, Médio", "0.91, Bom", "1.50, Bom",
                "1.51, Muito bom" })
        void magnesiumFromTable52(String magnesium, String expected) {
            assertThat(interpret(layer(SoilRegion.MINAS_GERAIS, "Café", "2", magnesium, "0.2", null, "3"),
                    InterpretedAttribute.MAGNESIUM).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "K {0} mg → {1} (Quadro 5.3)")
        @CsvSource({ "15, Muito baixo", "16, Baixo", "40, Baixo", "41, Médio", "70, Médio", "71, Bom", "120, Bom",
                "121, Muito bom" })
        void potassiumFromTable53(String milligrams, String expected) {
            SoilInterpretationRequest request = new SoilInterpretationRequest(SoilRegion.MINAS_GERAIS, 0, "Café",
                    d("2"), d("1"), d("0.2"), null, null, d("3"),
                    Map.of(InterpretedAttribute.POTASSIUM, new PrintedContent(d(milligrams), InterpretationUnit.MG_DM3)));
            assertThat(interpret(request, InterpretedAttribute.POTASSIUM).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "V% → {2} (Quadro 5.2)")
        @CsvSource({ "2, 8, Muito baixo", "4, 6, Baixo", "4.01, 5.99, Médio", "8, 2, Bom", "8.01, 1.99, Muito bom" })
        void baseSaturationFromTable52(String calcium, String potentialAcidity, String expected) {
            assertThat(interpret(layer(SoilRegion.MINAS_GERAIS, "Café", calcium, "0", "0", null, potentialAcidity),
                    InterpretedAttribute.BASE_SATURATION).className()).isEqualTo(expected);
        }

        @Test
        void aluminumSaturationUsesHighAndVeryHighInsteadOfGood() {
            // Nota 11 do Quadro 5.2: para Al, H+Al e m%, "alto" e "muito alto" no lugar de "bom" e "muito bom".
            AttributeInterpretation m = interpret(layer(SoilRegion.MINAS_GERAIS, "Café", "0.3", "0", "0", "0.7", "4"),
                    InterpretedAttribute.ALUMINUM_SATURATION);
            assertThat(m.className()).isEqualTo("Alto"); // m = 70 %
            assertThat(m.scale()).containsExactly("Muito baixo", "Baixo", "Médio", "Alto", "Muito alto");
        }
    }

    @Nested
    class SaoPaulo {

        @ParameterizedTest(name = "Ca {0} cmolc → {1} (Quadro 4.3, em mmolc)")
        @CsvSource({ "0.3, Baixo", "0.35, Médio", "0.7, Médio", "0.71, Alto" })
        void calciumFromTable43InMillimoles(String calcium, String expected) {
            // 0,35 cmolc = 3,5 mmolc: cai no vão entre 0-3 e 4-7 e vai para a classe de cima.
            AttributeInterpretation ca = interpret(layer(SoilRegion.SAO_PAULO, "Cana-de-açúcar", calcium, "1", "0.2",
                    null, "3"), InterpretedAttribute.CALCIUM);
            assertThat(ca.className()).isEqualTo(expected);
            assertThat(ca.unit()).isEqualTo(InterpretationUnit.MMOLC_DM3);
            assertThat(ca.source()).contains("Boletim").contains("1996");
        }

        @ParameterizedTest(name = "Mg {0} cmolc → {1} (Quadro 4.3)")
        @CsvSource({ "0.4, Baixo", "0.5, Médio", "0.8, Médio", "0.81, Alto" })
        void magnesiumFromTable43(String magnesium, String expected) {
            assertThat(interpret(layer(SoilRegion.SAO_PAULO, "Cana-de-açúcar", "2", magnesium, "0.2", null, "3"),
                    InterpretedAttribute.MAGNESIUM).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "K {0} mmolc impresso → {1} (Quadro 4.1)")
        @CsvSource({ "0.7, Muito baixo", "0.8, Baixo", "1.5, Baixo", "1.6, Médio", "3.0, Médio", "3.1, Alto",
                "6.0, Alto", "6.1, Muito alto" })
        void potassiumFromTable41WithoutExtractorAssumption(String millimoles, String expected) {
            SoilInterpretationRequest request = new SoilInterpretationRequest(SoilRegion.SAO_PAULO, 0, "Cana-de-açúcar",
                    d("2"), d("1"), d(millimoles).movePointLeft(1), null, null, d("3"),
                    Map.of(InterpretedAttribute.POTASSIUM, new PrintedContent(d(millimoles), InterpretationUnit.MMOLC_DM3)));
            AttributeInterpretation k = interpret(request, InterpretedAttribute.POTASSIUM);
            assertThat(k.className()).isEqualTo(expected);
            // O Boletim 100: para o K, o extrator não muda a interpretação.
            assertThat(k.assumptions()).noneMatch(text -> text.contains("Mehlich"));
        }

        @ParameterizedTest(name = "V% → {2} (Quadro 4.2)")
        @CsvSource({ "2.5, 7.5, Muito baixa", "2.6, 7.4, Baixa", "7, 3, Média", "9, 1, Alta", "9.1, 0.9, Muito alta" })
        void baseSaturationFromTable42(String calcium, String potentialAcidity, String expected) {
            assertThat(interpret(layer(SoilRegion.SAO_PAULO, "Cana-de-açúcar", calcium, "0", "0", null,
                    potentialAcidity), InterpretedAttribute.BASE_SATURATION).className()).isEqualTo(expected);
        }

        @Test
        void aluminumSaturationHasNoClassInTheBoletim() {
            AttributeInterpretation m = interpret(layer(SoilRegion.SAO_PAULO, "Cana-de-açúcar", "2", "1", "0.2", "0.5",
                    "3"), InterpretedAttribute.ALUMINUM_SATURATION);
            assertThat(m.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(m.reason()).contains("não classifica");
            assertThat(m.value()).isEqualByComparingTo("13.5"); // o número continua visível: 0,5 / 3,7
        }
    }

    @Nested
    class South {

        @ParameterizedTest(name = "Ca {0} cmolc → {1} (Tabela 6.11)")
        @CsvSource({ "1.99, Baixo", "2.0, Médio", "4.0, Médio", "4.01, Alto" })
        void calciumFromTable611(String calcium, String expected) {
            assertThat(interpret(layer(SoilRegion.SOUTH, "Soja", calcium, "1", "0.2", null, "3"),
                    InterpretedAttribute.CALCIUM).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "Mg {0} cmolc → {1} (Tabela 6.11)")
        @CsvSource({ "0.49, Baixo", "0.5, Médio", "1.0, Médio", "1.01, Alto" })
        void magnesiumFromTable611(String magnesium, String expected) {
            assertThat(interpret(layer(SoilRegion.SOUTH, "Soja", "3", magnesium, "0.2", null, "3"),
                    InterpretedAttribute.MAGNESIUM).className()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0}, K {1} mg, T {2} → {3}")
        @CsvSource({
                // Grupo 2 (grãos), Tabela 6.9.
                "Soja, 60, 7.5, Médio",
                "Soja, 61, 7.5, Alto",
                "Milho, 60, 7.6, Baixo",
                "Trigo, 240, 20, Alto",
                "Feijão, 271, 31, Muito alto",
                // Grupo 1, Tabela 6.8.
                "Batata, 60, 7.5, Baixo",
                "Tomate, 181, 10, Alto",
                // Grupo 3, Tabela 6.10.
                "Cana-de-açúcar, 45, 7.5, Médio",
                "Eucalipto, 15, 7.5, Muito baixo"
        })
        void potassiumByCropGroupAndCec(String crop, String milligrams, String totalCec, String expected) {
            // T = Ca + Mg + K + H+Al: Ca = 1, Mg = 0, K = 0; H+Al fecha o T do caso.
            String potentialAcidity = new BigDecimal(totalCec).subtract(BigDecimal.ONE).toPlainString();
            SoilInterpretationRequest request = new SoilInterpretationRequest(SoilRegion.SOUTH, 0, crop, d("1"), d("0"),
                    d("0"), null, null, d(potentialAcidity),
                    Map.of(InterpretedAttribute.POTASSIUM, new PrintedContent(d(milligrams), InterpretationUnit.MG_DM3)));
            AttributeInterpretation k = interpret(request, InterpretedAttribute.POTASSIUM);
            assertThat(k.className()).isEqualTo(expected);
            assertThat(k.source()).contains("RS/SC");
        }

        @Test
        void potassiumNeedsTheCropBecauseTheTableDependsOnTheGroup() {
            AttributeInterpretation k = interpret(layer(SoilRegion.SOUTH, null, "3", "1", "0.2", null, "3"),
                    InterpretedAttribute.POTASSIUM);
            assertThat(k.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(k.reason()).contains("cultura");
        }

        @Test
        void potassiumOfACropOutsideAnnex2IsNotGuessed() {
            AttributeInterpretation k = interpret(layer(SoilRegion.SOUTH, "Algodão", "3", "1", "0.2", null, "3"),
                    InterpretedAttribute.POTASSIUM);
            assertThat(k.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(k.reason()).contains("Algodão").contains("Anexo 2");
        }

        @Test
        void baseAndAluminumSaturationHaveNoClassInTheManual() {
            SoilInterpretationRequest request = layer(SoilRegion.SOUTH, "Soja", "3", "1", "0.2", "0.5", "3");
            assertThat(interpret(request, InterpretedAttribute.BASE_SATURATION).status())
                    .isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(interpret(request, InterpretedAttribute.ALUMINUM_SATURATION).status())
                    .isEqualTo(InterpretationStatus.NOT_AVAILABLE);
        }
    }

    @Nested
    class Rules {

        @Test
        void undefinedRegionHasNoClassForAnything() {
            SoilInterpretation result = service.interpret(layer(SoilRegion.UNDEFINED, "Soja", "3", "1", "0.2", "0.5",
                    "3"));
            assertThat(result.attributes()).hasSize(InterpretedAttribute.values().length)
                    .allMatch(a -> a.status() == InterpretationStatus.NOT_AVAILABLE);
            assertThat(result.attributes().get(0).reason()).contains("UF");
            assertThat(result.manual()).isNull();
        }

        @Test
        void unknownDepthIsReadAsTheSurfaceLayerAndSaysSo() {
            SoilInterpretationRequest request = new SoilInterpretationRequest(SoilRegion.CERRADO, null, "Soja", d("3"),
                    d("1"), d("0.2"), null, null, d("3"), Map.of());
            AttributeInterpretation ca = interpret(request, InterpretedAttribute.CALCIUM);
            assertThat(ca.status()).isEqualTo(InterpretationStatus.AVAILABLE);
            assertThat(ca.assumptions()).anyMatch(text -> text.contains("Profundidade não informada"));
        }

        @Test
        void withoutClassTheContentIsStillShownAsPrinted() {
            // Camada de 20-40 cm em MG: sem classe, mas o K aparece como o laudo imprime (47 mg).
            SoilInterpretationRequest subsoil = new SoilInterpretationRequest(SoilRegion.MINAS_GERAIS, 20, "Soja",
                    d("0.88"), d("0.29"), d("0.1202"), null, d("0.97"), d("4.5"),
                    Map.of(InterpretedAttribute.POTASSIUM, new PrintedContent(d("47"), InterpretationUnit.MG_DM3)));

            AttributeInterpretation k = interpret(subsoil, InterpretedAttribute.POTASSIUM);
            assertThat(k.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(k.value()).isEqualByComparingTo("47");
            assertThat(k.unit()).isEqualTo(InterpretationUnit.MG_DM3);
        }

        @Test
        void missingContentIsNotAvailableWithTheReason() {
            AttributeInterpretation v = interpret(layer(SoilRegion.CERRADO, "Soja", "3", "1", "0.2", null, null),
                    InterpretedAttribute.BASE_SATURATION);
            assertThat(v.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
            assertThat(v.reason()).contains("H+Al");
        }

        @Test
        void positionIsOneBasedInTheScale() {
            AttributeInterpretation ca = interpret(layer(SoilRegion.MINAS_GERAIS, "Café", "2.5", "1", "0.2", null, "3"),
                    InterpretedAttribute.CALCIUM);
            assertThat(ca.className()).isEqualTo("Bom");
            assertThat(ca.position()).isEqualTo(4);
            assertThat(ca.scale()).hasSize(5);
        }
    }
}
