package com.safralogic.backend.modules.soilanalysis.domain.service;

import com.safralogic.backend.modules.agrocalculator.infrastructure.adapter.SoilSampleCationComplexCalculator;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Objects;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;
import com.safralogic.backend.modules.soilanalysis.domain.model.DeclaredIndices;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReconciliation;

/**
 * Oráculos que não saem da implementação:
 *  - exercício resolvido de LOPES & GUILHERME, Interpretação de análise de solo
 *    (ANDA, Boletim Técnico 2, ed. rev. 2004): Ca 0,4 · Mg 0,1 · K 0,05 · Al 1,5
 *    · H+Al 5,2 → SB 0,55 · T 5,75 · V 9,6% · m 73,2%, como o manual imprime;
 *  - laudos reais extraídos no banco de desenvolvimento (UNISC e AGROLAB
 *    CERRADO), com os índices que cada laboratório imprimiu.
 * Teores já em cmolc/dm3 (K convertido de mg/dm3 por 391, como o conversor faz).
 */
class LayerReconcilerTest {

    private final LayerReconciler reconciler = new LayerReconciler(new SoilSampleCationComplexCalculator());

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static LayerContents contents(String ca, String mg, String k, String na, String al,
            String hAl) {
        return new LayerContents(d(ca), d(mg), d(k), d(na), d(al), d(hAl));
    }

    private static DeclaredIndices declared(String sb, String t, String v, String m) {
        return new DeclaredIndices(d(sb), d(t), d(v), d(m));
    }

    private static IndexCheck check(LayerReconciliation result, ReconciledIndex index) {
        return result.checks().stream()
                .filter(c -> c.index() == index)
                .findFirst()
                .orElseThrow();
    }

    // ---------- oráculo do manual ----------

    @Test
    void reconcile_manualExample_confereOsQuatroIndicesComoOk() {
        LayerReconciliation result = reconciler.reconcile(
                contents("0.4", "0.1", "0.05", null, "1.5", "5.2"),
                declared("0.55", "5.75", "9.6", "73.2"));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(result.checks()).hasSize(4)
                .allSatisfy(c -> assertThat(c.status()).isEqualTo(ConsistencyStatus.OK));
        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).calculated())
                .isEqualByComparingTo("73.17");
    }

    // ---------- critério do card: Al trocado de coluna ----------

    /*
     * Al lido com o valor da coluna vizinha (H+Al 5,2), H+Al lido certo. SB e T
     * não usam o Al: só o m% pode acusar o erro — e é o que decide gesso.
     */
    @Test
    void reconcile_aluminumReadFromNeighbourColumn_marcaDivergenteSoNoMPercent() {
        LayerReconciliation result = reconciler.reconcile(
                contents("0.4", "0.1", "0.05", null, "5.2", "5.2"),
                declared("0.55", "5.75", "9.6", "73.2"));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(check(result, ReconciledIndex.SUM_OF_BASES).status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(check(result, ReconciledIndex.TOTAL_CEC).status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(check(result, ReconciledIndex.BASE_SATURATION).status()).isEqualTo(ConsistencyStatus.OK);
    }

    // ---------- laudos reais: arredondamento não pode virar alarme ----------

    /*
     * UNISC, 1ª amostra: Ca 11,8 · Mg 4,7 · K 236 mg (0,6036) · Al 0,1 · H+Al 6,0;
     * laudo imprime SB 17,1 · T 23,1 · V 74,0 · m 0,7. Recalculado m = 0,58%:
     * 17% de divergência relativa, só porque o Al saiu com uma casa (0,1).
     * Leitura correta — tem de ficar OK.
     */
    @Test
    void reconcile_realUniscLayerWithAluminumRoundedToOneDecimal_naoAcusaDivergencia() {
        LayerReconciliation result = reconciler.reconcile(
                contents("11.8", "4.7", "0.6036", null, "0.1", "6.0"),
                declared("17.1", "23.1", "74.0", "0.7"));

        IndexCheck aluminum = check(result, ReconciledIndex.ALUMINUM_SATURATION);
        assertThat(aluminum.status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(aluminum.divergencePct()).isGreaterThan(new BigDecimal("15"));
        assertThat(result.status()).isEqualTo(ConsistencyStatus.OK);
    }

    /* UNISC, 4ª amostra: m recalculado 0,40 contra 0,3 impresso — 33% relativos, OK. */
    @Test
    void reconcile_realUniscLayerWithThirtyPercentRelativeGap_continuaOk() {
        LayerReconciliation result = reconciler.reconcile(
                contents("18.5", "5.6", "0.8184", null, "0.1", "5.7"),
                declared("25.0", "30.6", "81.5", "0.3"));

        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.OK);
    }

    /* Mesma amostra UNISC, com o Al lido do valor do K (0,6): 3,4% contra 0,7%. */
    @Test
    void reconcile_realUniscLayerWithAluminumReadAsPotassium_acusaDivergencia() {
        LayerReconciliation result = reconciler.reconcile(
                contents("11.8", "4.7", "0.6036", null, "0.6036", "6.0"),
                declared("17.1", "23.1", "74.0", "0.7"));

        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
    }

    /* AGROLAB CERRADO 20-40 cm: Al com 2 casas; m 42,92 contra 42,9 impresso. */
    @Test
    void reconcile_realCerradoSubsoilLayer_confereTudoComoOk() {
        LayerReconciliation result = reconciler.reconcile(
                contents("0.88", "0.29", "0.1202", null, "0.97", "4.90"),
                declared("1.29", "6.19", "20.8", "42.9"));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.OK);
    }

    /* A mesma camada com o Al lido do valor da coluna do Mg (0,29), Mg lido certo. */
    @Test
    void reconcile_realCerradoSubsoilWithAluminumReadAsMagnesium_acusaNoMPercent() {
        LayerReconciliation result = reconciler.reconcile(
                contents("0.88", "0.29", "0.1202", null, "0.29", "4.90"),
                declared("1.29", "6.19", "20.8", "42.9"));

        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
    }

    // ---------- m% impresso zero ----------

    /* Solo corrigido imprime m% = 0; o Al lido 0 confirma. Antes, declarado 0 passava sem conferir. */
    @Test
    void reconcile_declaredAluminumSaturationZeroAndAluminumZero_marcaOk() {
        LayerReconciliation result = reconciler.reconcile(
                contents("18.2", "4.9", "0.6394", null, "0.0", "5.4"),
                declared(null, null, null, "0.0"));

        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.OK);
    }

    @Test
    void reconcile_declaredAluminumSaturationZeroButAluminumHigh_acusaDivergencia() {
        LayerReconciliation result = reconciler.reconcile(
                contents("2.0", "0.8", "0.2", null, "1.2", "4.0"),
                declared(null, null, null, "0.0"));

        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
    }

    // ---------- ausências ----------

    @Test
    void reconcile_onlyAluminumSaturationDeclared_confereSoOMPercent() {
        LayerReconciliation result = reconciler.reconcile(
                contents("0.4", "0.1", "0.05", null, "1.5", "5.2"),
                declared(null, null, null, "73.2"));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(check(result, ReconciledIndex.SUM_OF_BASES).status())
                .isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.OK);
    }

    /* Laudo padrão IAC/SP: H+Al sem Al separado. m% declarado não tem com que ser conferido. */
    @Test
    void reconcile_declaredAluminumSaturationWithoutAluminum_marcaMPercentNotPossible() {
        LayerReconciliation result = reconciler.reconcile(
                contents("2.5", "1.2", "0.3", null, null, "6.0"),
                declared("4.0", "10.0", "40.0", "9.1"));

        assertThat(check(result, ReconciledIndex.ALUMINUM_SATURATION).status())
                .isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
        assertThat(result.status()).isEqualTo(ConsistencyStatus.OK);
    }

    @Test
    void reconcile_missingRequiredContent_marcaTudoNotPossibleSemLancar() {
        LayerReconciliation result = reconciler.reconcile(
                contents("2.5", "1.2", null, null, "0.4", "6.0"),
                declared("4.0", "10.0", "40.0", "9.1"));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
        assertThat(result.maxDivergencePct()).isNull();
        assertThat(result.checks()).hasSize(4)
                .allSatisfy(c -> assertThat(c.status()).isEqualTo(ConsistencyStatus.NOT_POSSIBLE));
    }

    @Test
    void reconcile_noDeclaredIndices_marcaNotPossible() {
        LayerReconciliation result = reconciler.reconcile(
                contents("2.5", "1.2", "0.3", null, "0.4", "6.0"),
                declared(null, null, null, null));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.NOT_POSSIBLE);
        assertThat(result.maxDivergencePct()).isNull();
    }

    // ---------- compatibilidade dos índices antigos ----------

    /*
     * Regra dos índices antigos não muda: 5% relativo. Caso real que já estava
     * no teste do serviço: V% recalculado 36,081 contra 36,1 impresso.
     */
    @Test
    void reconcile_baseSaturationRoundedByLab_registraDivergenciaPequenaENaoZero() {
        LayerReconciliation result = reconciler.reconcile(
                contents("1.87", "0.63", "0.17", null, "0.52", "4.73"),
                declared("2.67", "7.40", "36.1", null));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.OK);
        assertThat(result.maxDivergencePct()).isGreaterThan(BigDecimal.ZERO)
                .isLessThan(BigDecimal.ONE);
    }

    @Test
    void reconcile_sumOfBasesOffByMoreThanFivePercent_marcaSoSbDivergente() {
        LayerReconciliation result = reconciler.reconcile(
                contents("2.5", "1.2", "0.3", null, "0.4", "6.0"),
                declared("9.9", "10.0", "40.0", null));

        assertThat(result.status()).isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(check(result, ReconciledIndex.SUM_OF_BASES).status())
                .isEqualTo(ConsistencyStatus.DIVERGENT);
        assertThat(check(result, ReconciledIndex.TOTAL_CEC).status()).isEqualTo(ConsistencyStatus.OK);
    }

    /* maxDivergencePct = maior divergência relativa entre os índices conferidos. */
    @Test
    void reconcile_anyLayer_derivaMaxDivergenceDoDetalhe() {
        LayerReconciliation result = reconciler.reconcile(
                contents("2.5", "1.2", "0.3", null, "0.4", "6.0"),
                declared("9.9", "10.0", "40.0", null));

        BigDecimal maxOfChecks = result.checks().stream()
                .map(IndexCheck::divergencePct)
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElseThrow();
        assertThat(result.maxDivergencePct()).isEqualByComparingTo(maxOfChecks);
    }
}
