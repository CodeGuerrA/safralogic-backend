package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;

/**
 * Compara a leitura do modelo com o gabarito de um laudo, campo a campo (EXT-04). Como na
 * prática de avaliação de extração: identificação e unidade exatas, números com tolerância
 * (1 %), e um valor onde o laudo não traz nada conta como erro — inventar é o pior defeito.
 * As camadas são pareadas pela ordem, que o prompt manda seguir.
 */
public final class ExtractionAccuracy {

    private static final BigDecimal TOLERANCE = new BigDecimal("0.01");

    /** Os grupos que o relatório separa; as metas são por grupo. */
    public enum FieldGroup {
        CATIONS, UNITS, IDENTIFICATION, OTHER, DECLARED_INDICES, EXTRACTORS
    }

    /** Um campo de uma camada: o esperado, o lido e se confere. */
    public record FieldCheck(String caseId, int layer, String field, FieldGroup group, String expected,
            String actual, boolean correct) {
    }

    private record CationField(String name, Function<ExtractedLayer, ExtractedValue> reader) {
    }

    private record NumericField(String name, FieldGroup group, Function<ExtractedLayer, BigDecimal> reader) {
    }

    private static final List<CationField> CATIONS = List.of(
            new CationField("calcium", ExtractedLayer::calcium),
            new CationField("magnesium", ExtractedLayer::magnesium),
            new CationField("potassium", ExtractedLayer::potassium),
            new CationField("sodium", ExtractedLayer::sodium),
            new CationField("aluminum", ExtractedLayer::aluminum),
            new CationField("potentialAcidity", ExtractedLayer::potentialAcidity));

    private static final List<NumericField> NUMBERS = List.of(
            new NumericField("clay", FieldGroup.OTHER, layer -> layer.clay() == null ? null : layer.clay().value()),
            new NumericField("phWater", FieldGroup.OTHER, ExtractedLayer::phWater),
            new NumericField("smpIndex", FieldGroup.OTHER, ExtractedLayer::smpIndex),
            new NumericField("organicMatter", FieldGroup.OTHER, ExtractedLayer::organicMatter),
            new NumericField("phosphorus", FieldGroup.OTHER, ExtractedLayer::phosphorus),
            new NumericField("declaredSumOfBases", FieldGroup.DECLARED_INDICES, ExtractedLayer::declaredSumOfBases),
            new NumericField("declaredTotalCec", FieldGroup.DECLARED_INDICES, ExtractedLayer::declaredTotalCec),
            new NumericField("declaredBaseSaturation", FieldGroup.DECLARED_INDICES, ExtractedLayer::declaredBaseSaturation),
            new NumericField("declaredAluminumSaturation", FieldGroup.DECLARED_INDICES,
                    ExtractedLayer::declaredAluminumSaturation),
            // EXT-07.
            new NumericField("phCacl2", FieldGroup.OTHER, ExtractedLayer::phCacl2),
            new NumericField("sulfur", FieldGroup.OTHER, ExtractedLayer::sulfur),
            new NumericField("boron", FieldGroup.OTHER, ExtractedLayer::boron),
            new NumericField("copper", FieldGroup.OTHER, ExtractedLayer::copper),
            new NumericField("iron", FieldGroup.OTHER, ExtractedLayer::iron),
            new NumericField("manganese", FieldGroup.OTHER, ExtractedLayer::manganese),
            new NumericField("zinc", FieldGroup.OTHER, ExtractedLayer::zinc),
            new NumericField("sand", FieldGroup.OTHER, layer -> layer.sand() == null ? null : layer.sand().value()),
            new NumericField("silt", FieldGroup.OTHER, layer -> layer.silt() == null ? null : layer.silt().value()));

    /** Campos comparados exatos (enum): unidades e extratores (EXT-07). */
    private record ExactField(String name, FieldGroup group, Function<ExtractedLayer, Object> reader) {
    }

    private static final List<ExactField> EXACT = List.of(
            new ExactField("organicMatter.unit", FieldGroup.UNITS, ExtractedLayer::organicMatterUnit),
            new ExactField("sand.unit", FieldGroup.UNITS, layer -> layer.sand() == null ? null : layer.sand().unit()),
            new ExactField("silt.unit", FieldGroup.UNITS, layer -> layer.silt() == null ? null : layer.silt().unit()),
            new ExactField("phosphorusMethod", FieldGroup.EXTRACTORS, ExtractedLayer::phosphorusMethod),
            new ExactField("potassiumMethod", FieldGroup.EXTRACTORS, ExtractedLayer::potassiumMethod));

    private ExtractionAccuracy() {
    }

    public static List<FieldCheck> compare(String caseId, ExtractedSoilReport expected, ExtractedSoilReport actual) {
        List<ExtractedLayer> expectedLayers = layers(expected);
        List<ExtractedLayer> actualLayers = layers(actual);
        List<FieldCheck> checks = new ArrayList<>();
        for (int index = 0; index < Math.max(expectedLayers.size(), actualLayers.size()); index++) {
            ExtractedLayer wanted = index < expectedLayers.size() ? expectedLayers.get(index) : null;
            ExtractedLayer read = index < actualLayers.size() ? actualLayers.get(index) : null;
            checks.addAll(compareLayer(caseId, index, wanted, read));
        }
        return checks;
    }

    /** Com uma das duas camadas ausente, todos os campos contam como erro. */
    private static List<FieldCheck> compareLayer(String caseId, int index, ExtractedLayer wanted, ExtractedLayer read) {
        boolean paired = wanted != null && read != null;
        List<FieldCheck> checks = new ArrayList<>();
        for (CationField cation : CATIONS) {
            ExtractedValue want = wanted == null ? null : cation.reader().apply(wanted);
            ExtractedValue got = read == null ? null : cation.reader().apply(read);
            BigDecimal wantValue = want == null ? null : want.value();
            BigDecimal gotValue = got == null ? null : got.value();
            checks.add(check(caseId, index, cation.name(), FieldGroup.CATIONS, wantValue, gotValue,
                    paired && numbersMatch(wantValue, gotValue)));
            Object wantUnit = want == null ? null : want.unit();
            Object gotUnit = got == null ? null : got.unit();
            checks.add(check(caseId, index, cation.name() + ".unit", FieldGroup.UNITS, wantUnit, gotUnit,
                    paired && Objects.equals(wantUnit, gotUnit)));
        }
        Object wantClayUnit = wanted == null || wanted.clay() == null ? null : wanted.clay().unit();
        Object gotClayUnit = read == null || read.clay() == null ? null : read.clay().unit();
        checks.add(check(caseId, index, "clay.unit", FieldGroup.UNITS, wantClayUnit, gotClayUnit,
                paired && Objects.equals(wantClayUnit, gotClayUnit)));

        String wantLabel = wanted == null ? null : trimmed(wanted.sampleLabel());
        String gotLabel = read == null ? null : trimmed(read.sampleLabel());
        checks.add(check(caseId, index, "sampleLabel", FieldGroup.IDENTIFICATION, wantLabel, gotLabel,
                paired && Objects.equals(wantLabel, gotLabel)));
        Integer wantFrom = wanted == null ? null : wanted.depthFromCm();
        Integer gotFrom = read == null ? null : read.depthFromCm();
        checks.add(check(caseId, index, "depthFromCm", FieldGroup.IDENTIFICATION, wantFrom, gotFrom,
                paired && Objects.equals(wantFrom, gotFrom)));
        Integer wantPage = wanted == null ? null : wanted.pageNumber();
        Integer gotPage = read == null ? null : read.pageNumber();
        checks.add(check(caseId, index, "pageNumber", FieldGroup.IDENTIFICATION, wantPage, gotPage,
                paired && Objects.equals(wantPage, gotPage)));
        Integer wantTo = wanted == null ? null : wanted.depthToCm();
        Integer gotTo = read == null ? null : read.depthToCm();
        checks.add(check(caseId, index, "depthToCm", FieldGroup.IDENTIFICATION, wantTo, gotTo,
                paired && Objects.equals(wantTo, gotTo)));

        for (NumericField number : NUMBERS) {
            BigDecimal want = wanted == null ? null : number.reader().apply(wanted);
            BigDecimal got = read == null ? null : number.reader().apply(read);
            checks.add(check(caseId, index, number.name(), number.group(), want, got,
                    paired && numbersMatch(want, got)));
        }
        for (ExactField field : EXACT) {
            Object want = wanted == null ? null : field.reader().apply(wanted);
            Object got = read == null ? null : field.reader().apply(read);
            checks.add(check(caseId, index, field.name(), field.group(), want, got,
                    paired && Objects.equals(want, got)));
        }
        return checks;
    }

    /** Ambos nulos conferem; um nulo e outro não, é erro; senão, até 1 % do esperado. */
    static boolean numbersMatch(BigDecimal expected, BigDecimal actual) {
        if (expected == null || actual == null) {
            return expected == actual;
        }
        return expected.subtract(actual).abs().compareTo(expected.abs().multiply(TOLERANCE)) <= 0;
    }

    private static FieldCheck check(String caseId, int layer, String field, FieldGroup group, Object expected,
            Object actual, boolean correct) {
        return new FieldCheck(caseId, layer, field, group, text(expected), text(actual), correct);
    }

    private static String text(Object value) {
        if (value instanceof BigDecimal number) {
            return number.stripTrailingZeros().toPlainString();
        }
        return value == null ? "—" : value.toString();
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static List<ExtractedLayer> layers(ExtractedSoilReport report) {
        return report == null || report.layers() == null ? List.of() : report.layers();
    }
}
