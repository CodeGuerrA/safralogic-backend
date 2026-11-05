package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentStep;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.parity.CalculatorHarness.Gen;
import com.safralogic.backend.modules.reports.application.service.SoilCalculationCsv;

/**
 * Vetores do CSV do histórico de cálculos: o texto exato (BOM, separador, CRLF, aspas, apóstrofo
 * contra fórmula, data em pt-BR) para documentos com células comuns e hostis.
 */
class CsvVectorsTest {

    private static final long SEED = 20261113L;
    private static final String[] TEXTS = {"3,53", "1.234,5", "-2,5", "-1.000", "=SOMA(A1)", "+55 11 9999", "-cmd|x",
            "@usuario", "Dose \"alta\"", "normal", "", "linha\ncom quebra", "\tcom tab", "0,00", "1.2.3", "12,", ",5",
            "R$ 180,00", "t/ha", "Laudo AGROLAB; camada de 0 a 20 cm", "ação ✓ ünï"};

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return m;
    }

    private static String pick(Gen gen) {
        return gen.chance(0.2) ? null : gen.pick(TEXTS);
    }

    private static List<Map<String, Object>> values(Gen gen, int max, boolean unit) {
        List<Map<String, Object>> out = new ArrayList<>();
        int n = gen.random.nextInt(max + 1);
        for (int i = 0; i < n; i++) {
            out.add(map("label", gen.pick(TEXTS), "value", gen.pick(TEXTS), "unit", unit && gen.chance(0.7) ? gen.pick(TEXTS) : null));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static SoilCalculationDocument document(Map<String, Object> in) {
        List<DocumentValue> inputs = new ArrayList<>();
        for (Map<String, Object> v : (List<Map<String, Object>>) in.get("inputs")) {
            inputs.add(new DocumentValue((String) v.get("label"), (String) v.get("value"), (String) v.get("unit")));
        }
        List<DocumentValue> results = new ArrayList<>();
        for (Map<String, Object> v : (List<Map<String, Object>>) in.get("results")) {
            results.add(new DocumentValue((String) v.get("label"), (String) v.get("value"), (String) v.get("unit")));
        }
        List<DocumentStep> steps = new ArrayList<>();
        for (Map<String, Object> s : (List<Map<String, Object>>) in.get("steps")) {
            steps.add(new DocumentStep((String) s.get("label"), "f", "s", (String) s.get("result"),
                    (String) s.get("unit"), null));
        }
        return new SoilCalculationDocument(((Number) in.get("id")).longValue(), 1L,
                AgronomicMethod.valueOf((String) in.get("method")), (String) in.get("methodName"), "f", "src",
                (List<String>) in.get("assumptions"), (String) in.get("reportOrigin"),
                in.get("createdAt") == null ? null : LocalDateTime.parse((String) in.get("createdAt")), inputs,
                results, steps, (List<String>) in.get("notes"));
    }

    @Test
    void writeVectors() throws IOException {
        Gen gen = new Gen(SEED);
        SoilCalculationCsv csv = new SoilCalculationCsv();
        List<Map<String, Object>> cases = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            List<Map<String, Object>> documents = new ArrayList<>();
            int count = gen.random.nextInt(4);
            for (int d = 0; d < count; d++) {
                List<Map<String, Object>> steps = new ArrayList<>();
                for (int s = gen.random.nextInt(4); s > 0; s--) {
                    steps.add(map("label", gen.pick(TEXTS), "result", pick(gen), "unit", pick(gen)));
                }
                documents.add(map("id", 1 + gen.random.nextInt(9999), "method",
                        gen.pick("LIMING_BASE_SATURATION", "CATION_BALANCE", "GYPSUM_BOLETIM_100"),
                        "methodName", gen.pick(TEXTS),
                        "createdAt", gen.chance(0.85) ? String.format("20%02d-%02d-%02dT%02d:%02d:00",
                                20 + gen.random.nextInt(8), 1 + gen.random.nextInt(12), 1 + gen.random.nextInt(28),
                                gen.random.nextInt(24), gen.random.nextInt(60)) : null,
                        "reportOrigin", pick(gen), "assumptions", gen.chance(0.5) ? List.of("a", "b") : null,
                        "inputs", values(gen, 4, true), "results", values(gen, 4, true), "steps", steps,
                        "notes", gen.chance(0.5) ? List.of(gen.pick(TEXTS), gen.pick(TEXTS)) : List.of()));
            }
            String text = new String(csv.write(documents.stream().map(CsvVectorsTest::document).toList()),
                    StandardCharsets.UTF_8);
            cases.add(map("name", "csv-" + i, "documents", documents, "expected", text));
        }
        ParityVectors.write("csv.json", Map.of("seed", SEED, "cases", cases));
        assertThat(cases).hasSize(400);
    }
}
