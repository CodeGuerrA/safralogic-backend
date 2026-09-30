package com.safralogic.backend.modules.soilanalysis.domain.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;
import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;

/**
 * Confere cada valor lido do laudo contra a faixa plausível (PlausibleRange).
 * Complementa a reconferência do LayerReconciler: aquela só funciona quando o
 * laudo imprime SB, T, V% ou m%; esta funciona sempre.
 *
 * Quando um teor passa do máximo, relê o número impresso nas unidades menores
 * que a lida (cmolc → mmolc → mg; % → g/kg) e sugere as que o trariam para
 * dentro da faixa: é o sinal de unidade trocada. A conversão é sempre a do
 * CationConcentrationConverter, a mesma usada para gravar.
 *
 * Não bloqueia nada: devolve a lista de avisos e quem decide é o agrônomo.
 */
public class LayerRangeChecker {

    private static final List<ReportedUnit> CATION_UNITS_COARSE_TO_FINE =
            List.of(ReportedUnit.CMOLC_DM3, ReportedUnit.MMOLC_DM3, ReportedUnit.MG_DM3);
    private static final List<ClayReportedUnit> CLAY_UNITS_COARSE_TO_FINE =
            List.of(ClayReportedUnit.PERCENT, ClayReportedUnit.G_KG);

    /** Teores medidos em carga: a faixa acompanha a unidade escolhida (cmolc ou mmolc). */
    private static final Set<PlausibleRange> CHARGE_BASED = EnumSet.of(PlausibleRange.CALCIUM,
            PlausibleRange.MAGNESIUM, PlausibleRange.POTASSIUM, PlausibleRange.SODIUM, PlausibleRange.ALUMINUM,
            PlausibleRange.POTENTIAL_ACIDITY);

    private final CationConcentrationConverter converter;

    public LayerRangeChecker(CationConcentrationConverter converter) {
        this.converter = converter;
    }

    /**
     * A tabela de faixas na unidade em que o agrônomo digita, para a calculadora
     * mostrar ao lado de cada campo o mesmo limite que a leitura do laudo confere.
     */
    public List<ReportedRange> rangesIn(ReportedUnit unit) {
        return Arrays.stream(PlausibleRange.values())
                .map(range -> CHARGE_BASED.contains(range)
                        ? new ReportedRange(range, converter.fromCmolcPerDm3(range.getMinimum(), unit),
                                converter.fromCmolcPerDm3(range.getMaximum(), unit))
                        : new ReportedRange(range, range.getMinimum(), range.getMaximum()))
                .toList();
    }

    public List<OutOfRangeValue> check(ExtractedLayer layer) {
        List<OutOfRangeValue> found = new ArrayList<>();
        checkPlain(found, PlausibleRange.PH_WATER, layer.phWater());
        checkPlain(found, PlausibleRange.SMP_INDEX, layer.smpIndex());
        checkCation(found, PlausibleRange.CALCIUM, layer.calcium(), ExchangeableCation.CALCIUM);
        checkCation(found, PlausibleRange.MAGNESIUM, layer.magnesium(), ExchangeableCation.MAGNESIUM);
        checkCation(found, PlausibleRange.POTASSIUM, layer.potassium(), ExchangeableCation.POTASSIUM);
        checkCation(found, PlausibleRange.SODIUM, layer.sodium(), ExchangeableCation.SODIUM);
        checkCation(found, PlausibleRange.ALUMINUM, layer.aluminum(), ExchangeableCation.ALUMINUM);
        checkPotentialAcidity(found, layer.potentialAcidity());
        checkClay(found, layer.clay());
        checkTextureSum(found, layer);
        checkPlain(found, PlausibleRange.ORGANIC_MATTER, layer.organicMatter());
        checkPlain(found, PlausibleRange.BASE_SATURATION, layer.declaredBaseSaturation());
        checkPlain(found, PlausibleRange.ALUMINUM_SATURATION, layer.declaredAluminumSaturation());
        // A ordem de exibição é a da tabela de faixas, não a destas chamadas.
        found.sort(Comparator.comparing(OutOfRangeValue::attribute));
        return List.copyOf(found);
    }

    /** Atributo sem unidade alternativa (pH, SMP, MO, saturações): só marca. */
    private static void checkPlain(List<OutOfRangeValue> found, PlausibleRange range, BigDecimal value) {
        if (value != null && !range.contains(value)) {
            found.add(OutOfRangeValue.of(range, value, List.of()));
        }
    }

    private void checkCation(List<OutOfRangeValue> found, PlausibleRange range, ExtractedValue printed,
            ExchangeableCation cation) {
        if (printed == null) {
            return;
        }
        checkWithUnits(found, range,
                converter.toCmolcPerDm3(printed.value(), cation, printed.unit()),
                finerThan(CATION_UNITS_COARSE_TO_FINE, printed.unit()),
                unit -> converter.toCmolcPerDm3(printed.value(), cation, unit));
    }

    private void checkPotentialAcidity(List<OutOfRangeValue> found, ExtractedValue printed) {
        if (printed == null) {
            return;
        }
        // Em mg/dm3 a conversão devolve null (H+Al é titulação): nem valor, nem sugestão.
        checkWithUnits(found, PlausibleRange.POTENTIAL_ACIDITY,
                converter.potentialAcidityToCmolcPerDm3(printed.value(), printed.unit()),
                finerThan(CATION_UNITS_COARSE_TO_FINE, printed.unit()),
                unit -> converter.potentialAcidityToCmolcPerDm3(printed.value(), unit));
    }

    /** Só com as três frações lidas: areia + silte + argila têm de somar perto de 100 %. */
    private void checkTextureSum(List<OutOfRangeValue> found, ExtractedLayer layer) {
        if (layer.clay() == null || layer.sand() == null || layer.silt() == null) {
            return;
        }
        BigDecimal sum = Stream.of(layer.clay(), layer.sand(), layer.silt())
                .map(fraction -> converter.clayToPercent(fraction.value(), fraction.unit()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        checkPlain(found, PlausibleRange.TEXTURE_SUM, sum);
    }

    private void checkClay(List<OutOfRangeValue> found, ExtractedClay printed) {
        if (printed == null) {
            return;
        }
        checkWithUnits(found, PlausibleRange.CLAY,
                converter.clayToPercent(printed.value(), printed.unit()),
                finerThan(CLAY_UNITS_COARSE_TO_FINE, printed.unit()),
                unit -> converter.clayToPercent(printed.value(), unit));
    }

    private static <U extends Enum<U>> void checkWithUnits(List<OutOfRangeValue> found,
            PlausibleRange range, BigDecimal canonical, List<U> finerUnits,
            Function<U, BigDecimal> rereadAs) {
        if (canonical == null || range.contains(canonical)) {
            return;
        }
        // Unidade menor só explica valor alto demais; abaixo do mínimo não há pista.
        List<String> suspected = !range.isAboveMaximum(canonical) ? List.of()
                : finerUnits.stream()
                        .filter(unit -> {
                            BigDecimal reread = rereadAs.apply(unit);
                            return reread != null && range.contains(reread);
                        })
                        .map(Enum::name)
                        .toList();
        found.add(OutOfRangeValue.of(range, canonical, suspected));
    }

    private static <U> List<U> finerThan(List<U> coarseToFine, U printed) {
        return coarseToFine.subList(coarseToFine.indexOf(printed) + 1, coarseToFine.size());
    }
}
