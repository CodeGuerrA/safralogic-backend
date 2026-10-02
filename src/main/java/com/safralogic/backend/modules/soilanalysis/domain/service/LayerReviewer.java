package com.safralogic.backend.modules.soilanalysis.domain.service;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer.SoilAnalysisLayerBuilder;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.DeclaredIndices;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReconciliation;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

/**
 * Revisão humana de uma camada lida do laudo (EXT-08): aplica as correções do
 * agrônomo e confere de novo, sem fórmula própria — os mesmos LayerReconciler e
 * LayerRangeChecker da leitura recebem os valores corrigidos.
 *
 * Os índices que o laboratório imprimiu (SB, T, V%, m%) não são relidos do PDF:
 * cada IndexCheck guarda o declarado exatamente como veio, e é dele que a nova
 * conferência parte. O valor original de cada campo corrigido fica em
 * editedFields (o da primeira correção); voltar ao valor lido desfaz a edição.
 */
public class LayerReviewer {

    private final LayerReconciler reconciler;
    private final LayerRangeChecker rangeChecker;

    public LayerReviewer(LayerReconciler reconciler, LayerRangeChecker rangeChecker) {
        this.reconciler = reconciler;
        this.rangeChecker = rangeChecker;
    }

    /**
     * @param edits campo → novo valor; null apaga (o laudo não traz o teor). Sem
     *              edições é uma confirmação: a camada é conferida como está.
     */
    public SoilAnalysisLayer review(SoilAnalysisLayer layer, Map<EditableLayerField, BigDecimal> edits) {
        return review(layer, edits, Map.of());
    }

    /**
     * @param typedReadings para os campos corrigidos na unidade do laudo, o número
     *                      como digitado; o valor canônico em edits já vem convertido.
     *                      Campo corrigido sem leitura perde a leitura atual (o
     *                      número deixou de ser "como impresso"); o original fica.
     */
    public SoilAnalysisLayer review(SoilAnalysisLayer layer, Map<EditableLayerField, BigDecimal> edits,
            Map<EditableLayerField, LayerReading> typedReadings) {
        edits.forEach((field, value) -> field.requireStorable(value));
        Map<EditableLayerField, LayerReading> readings = copy(layer.getReadings());
        Map<EditableLayerField, LayerReading> originalReadings = copy(layer.getOriginalReadings());

        SoilAnalysisLayerBuilder builder = layer.toBuilder();
        Map<EditableLayerField, BigDecimal> edited = new EnumMap<>(EditableLayerField.class);
        if (layer.getEditedFields() != null) {
            // Camada lida antes da revisão existir vem com a coluna nula.
            edited.putAll(layer.getEditedFields());
        }
        edits.forEach((field, value) -> {
            // O original é o da leitura: a primeira correção o guarda, as seguintes não o trocam.
            boolean firstCorrection = !edited.containsKey(field);
            BigDecimal original = firstCorrection ? field.valueIn(layer) : edited.get(field);
            if (firstCorrection && readings.containsKey(field)) {
                originalReadings.put(field, readings.get(field));
            }
            LayerReading current = typedReadings.get(field);
            if (sameValue(original, value)) {
                edited.remove(field);
                // De volta ao lido: sem unidade digitada, o número volta a ser o impresso.
                LayerReading asPrinted = originalReadings.remove(field);
                current = current != null ? current : asPrinted;
            } else {
                edited.put(field, original);
            }
            if (current != null) {
                readings.put(field, current);
            } else {
                readings.remove(field);
            }
            field.write(builder, value);
        });
        builder.readings(readings.isEmpty() ? Map.of() : new EnumMap<>(readings))
                .originalReadings(originalReadings.isEmpty() ? Map.of() : new EnumMap<>(originalReadings));
        return reassess(builder.build(), edited);
    }

    private static Map<EditableLayerField, LayerReading> copy(Map<EditableLayerField, LayerReading> source) {
        Map<EditableLayerField, LayerReading> copy = new EnumMap<>(EditableLayerField.class);
        if (source != null) {
            copy.putAll(source);
        }
        return copy;
    }

    private SoilAnalysisLayer reassess(SoilAnalysisLayer layer, Map<EditableLayerField, BigDecimal> edited) {
        DeclaredIndices printed = printedIndices(layer.getIndexChecks());
        LayerReconciliation reconciliation = reconciler.reconcile(
                new LayerContents(layer.getCalcium(), layer.getMagnesium(), layer.getPotassium(),
                        layer.getSodium(), layer.getAluminum(), layer.getPotentialAcidity()),
                printed);
        List<OutOfRangeValue> outOfRange = rangeChecker.check(asReadInCanonicalUnits(layer, printed));
        return layer.toBuilder()
                // Cópia em EnumMap: aceita o original null (laudo sem o teor); Map.copyOf recusaria.
                .editedFields(edited.isEmpty() ? Map.of() : new EnumMap<>(edited))
                .consistencyStatus(ConsistencyStatus.ofLayer(reconciliation.status(), !outOfRange.isEmpty()))
                .maxDivergencePct(reconciliation.maxDivergencePct())
                .indexChecks(reconciliation.checks())
                .outOfRangeValues(outOfRange)
                .build();
    }

    /** Camadas lidas antes da conferência por índice não têm declarados: nada a conferir. */
    private static DeclaredIndices printedIndices(List<IndexCheck> checks) {
        Map<ReconciledIndex, BigDecimal> declared = new EnumMap<>(ReconciledIndex.class);
        if (checks != null) {
            checks.stream().filter(c -> c.declared() != null).forEach(c -> declared.put(c.index(), c.declared()));
        }
        return new DeclaredIndices(declared.get(ReconciledIndex.SUM_OF_BASES),
                declared.get(ReconciledIndex.TOTAL_CEC), declared.get(ReconciledIndex.BASE_SATURATION),
                declared.get(ReconciledIndex.ALUMINUM_SATURATION));
    }

    /**
     * A camada como se o laudo a imprimisse nas unidades canônicas, para as faixas
     * plausíveis (que continuam sugerindo unidade trocada, se o valor corrigido
     * ainda for impossível). As saturações declaradas também são conferidas.
     */
    private static ExtractedLayer asReadInCanonicalUnits(SoilAnalysisLayer layer, DeclaredIndices printed) {
        return new ExtractedLayer(layer.getSampleLabel(), layer.getDepthFromCm(), layer.getDepthToCm(),
                charge(layer.getCalcium()), charge(layer.getMagnesium()), charge(layer.getPotassium()),
                charge(layer.getSodium()), charge(layer.getAluminum()), charge(layer.getPotentialAcidity()),
                layer.getClayPercent() == null ? null
                        : new ExtractedClay(layer.getClayPercent(), ClayReportedUnit.PERCENT),
                layer.getPhWater(), layer.getSmpIndex(), layer.getOrganicMatter(), layer.getPhosphorus(),
                printed.sumOfBases(), printed.totalCec(), printed.baseSaturation(), printed.aluminumSaturation(),
                layer.getPhosphorusMethod(), layer.getPotassiumMethod(), layer.getOrganicMatterUnit(),
                layer.getPhCacl2(), layer.getSulfur(), layer.getBoron(), layer.getCopper(), layer.getIron(),
                layer.getManganese(), layer.getZinc(), percent(layer.getSandPercent()), percent(layer.getSiltPercent()),
                layer.getPageNumber(), layer.getSourceRowLabel());
    }

    private static ExtractedClay percent(BigDecimal fraction) {
        return fraction == null ? null : new ExtractedClay(fraction, ClayReportedUnit.PERCENT);
    }

    private static ExtractedValue charge(BigDecimal cmolcPerDm3) {
        return cmolcPerDm3 == null ? null : new ExtractedValue(cmolcPerDm3, ReportedUnit.CMOLC_DM3);
    }

    /** 2.50 e 2.5 são o mesmo teor: compara pelo valor, não pela escala. */
    private static boolean sameValue(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }
}
