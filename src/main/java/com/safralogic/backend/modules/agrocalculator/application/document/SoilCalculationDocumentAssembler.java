package com.safralogic.backend.modules.agrocalculator.application.document;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.safralogic.backend.modules.agrocalculator.application.document.SnapshotLabels.InputLabel;
import com.safralogic.backend.modules.agrocalculator.application.document.SnapshotLabels.ResultLabel;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentStep;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AluminumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SodiumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat;

/**
 * Monta o documento do cálculo a partir do snapshot, sem recalcular nada: rótulos do
 * SnapshotLabels, números na escala gravada (1,10 t/ha continua 1,10) e a fita como foi
 * gravada. Chave sem rótulo não aparece — o teste do catálogo garante que não existe.
 */
public class SoilCalculationDocumentAssembler {

    public SoilCalculationDocument assemble(SoilCalculation calculation) {
        Map<String, Object> input = calculation.getInput() == null ? Map.of() : calculation.getInput();
        Map<String, Object> result = calculation.getResult() == null ? Map.of() : calculation.getResult();
        return new SoilCalculationDocument(calculation.getId(), calculation.getFieldId(), calculation.getMethod(),
                calculation.getMethodName(), calculation.getFormula(), calculation.getSource(),
                calculation.getAssumptions(),
                calculation.getReportOrigin() == null ? null : calculation.getReportOrigin().description(),
                calculation.getCreatedAt(), inputs(calculation.getMethod(), input), results(result), steps(result),
                notes(result));
    }

    private List<DocumentValue> inputs(AgronomicMethod method, Map<String, Object> input) {
        List<DocumentValue> values = new ArrayList<>();
        addInputs(values, SnapshotLabels.SAMPLE, input, method, input);
        addInputs(values, SnapshotLabels.SAMPLE, map(input.get("sample")), method, input);
        addInputs(values, SnapshotLabels.METHOD, input, method, input);
        addInputs(values, SnapshotLabels.APPLICATION, map(input.get("application")), method, input);
        addInputs(values, SnapshotLabels.PRICE, map(input.get("price")), method, input);
        return values;
    }

    private void addInputs(List<DocumentValue> values, List<InputLabel> labels, Map<String, Object> source,
            AgronomicMethod method, Map<String, Object> root) {
        for (InputLabel label : labels) {
            Object value = source.get(label.key());
            if (value != null) {
                values.add(new DocumentValue(label.label(), inputText(label.key(), value, method),
                        inputUnit(label, source, root)));
            }
        }
    }

    private String inputText(String key, Object value, AgronomicMethod method) {
        return switch (key) {
            case "targetPh" -> TargetPh.valueOf(value.toString()).getLabel();
            case "cropCycleType" -> SnapshotLabels.CYCLE.getOrDefault(value.toString(), value.toString());
            case "crop" -> method == AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM
                    ? LimingCrop.valueOf(value.toString()).getLabel()
                    : Boletim100GypsumCrop.valueOf(value.toString()).getLabel();
            default -> text(value);
        };
    }

    private String inputUnit(InputLabel label, Map<String, Object> source, Map<String, Object> root) {
        return switch (label.unitSource()) {
            case NONE -> null;
            case FIXED -> label.fixedUnit();
            // O Al do SMP fica na raiz, com a unidade própria; os teores da amostra, com a da amostra.
            case CATION_UNIT -> cationSymbol(source.containsKey("unit") ? source.get("unit") : root.get("aluminumUnit"));
            case SUBSURFACE_CALCIUM_UNIT -> cationSymbol(root.get("calciumUnit"));
            case CLAY_UNIT -> "G_KG".equals(root.get("clayUnit")) ? "g/kg" : "%";
        };
    }

    private static String cationSymbol(Object unit) {
        return unit == null ? null : CationUnit.valueOf(unit.toString()).getSymbol();
    }

    /** Só o resultado do cálculo, com o mesmo rótulo e a mesma unidade do documento (quem lista o histórico usa). */
    public List<DocumentValue> assembleResults(SoilCalculation calculation) {
        return results(calculation.getResult() == null ? Map.of() : calculation.getResult());
    }

    private List<DocumentValue> results(Map<String, Object> result) {
        List<DocumentValue> values = new ArrayList<>();
        for (ResultLabel label : SnapshotLabels.RESULTS) {
            Object value = at(result, label.path());
            if (value != null) {
                values.add(new DocumentValue(label.label(), resultText(label.path(), value), label.unit()));
            }
        }
        for (ResultLabel label : SnapshotLabels.CATION_BALANCE) {
            Map<String, Object> indicator = map(result.get(label.path()));
            if (indicator.get("value") != null) {
                values.add(new DocumentValue(label.label(), indicatorText(indicator), label.unit()));
            }
        }
        return values;
    }

    private String resultText(String path, Object value) {
        return switch (path) {
            case "recommendation" -> SnapshotLabels.RECOMMENDATION.getOrDefault(value.toString(), value.toString());
            case "aluminumSaturationClass" -> AluminumSaturationClass.valueOf(value.toString()).getDescription();
            case "sodiumSaturationClass" -> SodiumSaturationClass.valueOf(value.toString()).getDescription();
            default -> text(value);
        };
    }

    /** "4,0 (dentro da faixa adequada, 2 a 10)": o valor com a leitura do manual. */
    private String indicatorText(Map<String, Object> indicator) {
        StringBuilder text = new StringBuilder(text(indicator.get("value")));
        Object interpretation = indicator.get("interpretation");
        if (interpretation != null) {
            text.append(" (").append(CationBalanceClass.valueOf(interpretation.toString()).getDescription()
                    .toLowerCase());
            Object lower = indicator.get("adequateLowerBound");
            Object upper = indicator.get("adequateUpperBound");
            if (lower != null && upper != null) {
                text.append(", ").append(text(lower)).append(" a ").append(text(upper));
            }
            text.append(')');
        }
        return text.toString();
    }

    private List<DocumentStep> steps(Map<String, Object> result) {
        Object steps = result.get("steps");
        if (!(steps instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(SoilCalculationDocumentAssembler::map)
                .map(step -> new DocumentStep(string(step.get("label")), string(step.get("formula")),
                        string(step.get("substitution")),
                        step.get("result") == null ? null : text(step.get("result")),
                        string(step.get("unit")), string(step.get("reference"))))
                .toList();
    }

    private List<String> notes(Map<String, Object> result) {
        List<String> notes = new ArrayList<>();
        for (String key : SnapshotLabels.NOTES) {
            Object value = result.get(key);
            if (value instanceof List<?> list) {
                list.stream().filter(Objects::nonNull).map(Object::toString).forEach(notes::add);
            } else if (value != null && !value.toString().isBlank()) {
                notes.add(value.toString());
            }
        }
        return notes;
    }

    /** Número em pt-BR na escala gravada: 1.10 → "1,10"; 3600 → "3.600". */
    static String text(Object value) {
        if (value instanceof BigDecimal number) {
            return AgronomicFormat.result(number, Math.max(number.scale(), 0));
        }
        if (value instanceof Number number) {
            return text(new BigDecimal(number.toString()));
        }
        return value.toString();
    }

    private static Object at(Map<String, Object> root, String path) {
        Object current = root;
        for (String key : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(key);
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return value instanceof Map<?, ?> found ? (Map<String, Object>) found : Map.of();
    }

    private static String string(Object value) {
        return value == null ? null : value.toString();
    }
}
