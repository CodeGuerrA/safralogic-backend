package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.parity.CalculatorHarness.Gen;

/**
 * Vetores da adubação de soja e milho pelos quatro manuais: todas as classes de P
 * e K, faixas de produtividade, cultivo e cultura antecedente, histórico do N do
 * milho no Cerrado, culturas fora de soja e milho e entradas aleatórias com
 * semente fixa.
 */
class FertilizationVectorsTest {

    private static final long SEED = 20261111L;
    private static final String[] UFS = {"RS", "SP", "MG", "GO", null};

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return m;
    }

    /** O extrator do P que cada manual tabela, para a classe de P existir na maioria dos casos. */
    private static String phosphorusMethod(Gen gen, String uf) {
        if (uf == null) {
            return "MEHLICH_1";
        }
        return switch (uf) {
            case "SP" -> gen.chance(0.9) ? "RESIN" : "MEHLICH_1";
            case "RS" -> gen.pick("MEHLICH_1", "MEHLICH_1", "MEHLICH_3", "RESIN");
            case "GO" -> gen.pick("MEHLICH_1", "MEHLICH_1", "RESIN", "BRAY_1");
            default -> gen.chance(0.9) ? "MEHLICH_1" : "RESIN";
        };
    }

    private static Map<String, Object> request(Gen gen, String uf, String crop) {
        Map<String, Object> request = map("uf", uf, "depthFromCm", 0, "crop", crop,
                "calcium", gen.dec(0.2, 9, 2), "magnesium", gen.dec(0.1, 3.5, 2),
                "potassium", gen.dec(0.01, 0.7, 3), "potentialAcidity", gen.dec(0.5, 12, 1));
        if (gen.chance(0.5)) {
            request.put("aluminum", gen.dec(0, 2, 1));
        }
        Map<String, Object> extended = new LinkedHashMap<>();
        if (gen.chance(0.95)) {
            extended.put("clayPercent", gen.dec(3, 85, 0));
        }
        if (gen.chance(0.95)) {
            extended.put("phosphorus", gen.dec(0, 50, 1));
            extended.put("phosphorusMethod", phosphorusMethod(gen, uf));
        }
        if (gen.chance(0.85)) {
            extended.put("potassiumMethod", "MEHLICH_1");
        }
        if (gen.chance(0.85)) {
            extended.put("organicMatter", gen.dec(0, 9, 1));
            extended.put("organicMatterUnit", gen.pick("PERCENT", "G_DM3", "DAG_KG", "G_KG"));
        }
        request.put("extended", extended);
        Map<String, Object> input = new LinkedHashMap<>();
        if (gen.chance(0.97)) {
            input.put("expectedYield", gen.chance(0.5) ? String.valueOf(1 + gen.random.nextInt(13)) : gen.dec(0.5, 14, 1));
        }
        if (gen.chance(0.6)) {
            input.put("croppingOrder", gen.pick("FIRST", "SECOND"));
        }
        if (gen.chance(0.6)) {
            input.put("previousCrop", gen.pick("LEGUME", "MIXED_OR_FALLOW", "GRASS"));
        }
        if (gen.chance(0.5)) {
            List<Map<String, Object>> history = new ArrayList<>();
            int entries = 1 + gen.random.nextInt(3);
            for (int i = 0; i < entries; i++) {
                history.add(map("type", gen.pick("LEGUME", "MIXED_OR_FALLOW", "GRASS"),
                        "sacksPerHectare", gen.dec(0, 120, gen.random.nextInt(2)), "yearsAgo", i + 1));
            }
            input.put("cropHistory", history);
        }
        request.put("fertilization", input);
        return request;
    }

    @Test
    void writeVectors() throws IOException {
        CalculatorHarness harness = new CalculatorHarness();
        Gen gen = new Gen(SEED);
        List<Map<String, Object>> cases = new ArrayList<>();
        int n = 0;
        // todas as classes de P (por teor) em soja e milho, em cada região
        for (String uf : UFS) {
            for (String crop : new String[] {"Soja", "Milho", "Trigo", null, "quinoa"}) {
                for (String p : new String[] {"0.5", "3", "6", "9", "14", "20", "35", "60"}) {
                    for (String yield : new String[] {"3", "6.5", "10"}) {
                        cases.add(harness.run("fertilization-grid-" + n++, "fertilization", map("uf", uf,
                                "depthFromCm", 0, "crop", crop, "calcium", "3.1", "magnesium", "0.9",
                                "potassium", "0.18", "potentialAcidity", "5.2",
                                "extended", map("clayPercent", "42", "phosphorus", p,
                                        "phosphorusMethod", uf != null && uf.equals("SP") ? "RESIN" : "MEHLICH_1",
                                        "potassiumMethod", "MEHLICH_1", "organicMatter", "3.2",
                                        "organicMatterUnit", "PERCENT"),
                                "fertilization", map("expectedYield", yield, "croppingOrder", "FIRST",
                                        "previousCrop", "LEGUME"))));
                    }
                }
            }
        }
        // todas as classes de K (cmolc) em cada região, soja
        for (String uf : UFS) {
            for (String k : new String[] {"0.02", "0.05", "0.1", "0.15", "0.2", "0.3", "0.5", "0.9"}) {
                for (String crop : new String[] {"Soja", "Milho"}) {
                    cases.add(harness.run("fertilization-k-" + n++, "fertilization", map("uf", uf, "depthFromCm", 0,
                            "crop", crop, "calcium", "2.1", "magnesium", "0.7", "potassium", k, "potentialAcidity", "6",
                            "extended", map("clayPercent", "25", "phosphorus", "8", "phosphorusMethod",
                                    uf != null && uf.equals("SP") ? "RESIN" : "MEHLICH_1", "potassiumMethod", "MEHLICH_1",
                                    "organicMatter", "2", "organicMatterUnit", "PERCENT"),
                            "fertilization", map("expectedYield", "4.5"))));
                }
            }
        }
        // histórico do N do milho no Cerrado
        cases.add(harness.run("fertilization-cerrado-nitrogen", "fertilization", map("uf", "GO", "depthFromCm", 0,
                "crop", "Milho", "calcium", "2", "magnesium", "0.8", "potassium", "0.2", "potentialAcidity", "4",
                "extended", map("clayPercent", "40", "phosphorus", "4", "phosphorusMethod", "MEHLICH_1",
                        "potassiumMethod", "MEHLICH_1", "organicMatter", "30", "organicMatterUnit", "G_DM3"),
                "fertilization", map("expectedYield", "8",
                        "cropHistory", List.of(map("type", "LEGUME", "sacksPerHectare", "65", "yearsAgo", 1),
                                map("type", "GRASS", "sacksPerHectare", "100", "yearsAgo", 2),
                                map("type", "MIXED_OR_FALLOW", "sacksPerHectare", "40", "yearsAgo", 3))))));
        // sem produtividade, produtividade zero e fora das tabelas
        for (String yield : new String[] {null, "0", "-1", "0.3", "1.4", "13", "20"}) {
            for (String uf : UFS) {
                cases.add(harness.run("fertilization-yield-" + n++, "fertilization", map("uf", uf, "depthFromCm", 0,
                        "crop", "Soja", "calcium", "2", "magnesium", "0.8", "potassium", "0.2", "potentialAcidity", "4",
                        "extended", map("clayPercent", "40", "phosphorus", "6", "phosphorusMethod",
                                uf != null && uf.equals("SP") ? "RESIN" : "MEHLICH_1", "potassiumMethod", "MEHLICH_1"),
                        "fertilization", map("expectedYield", yield))));
            }
        }
        for (int i = 0; i < 1500; i++) {
            String uf = gen.pick(UFS);
            cases.add(harness.run("fertilization-random-" + i, "fertilization",
                    request(gen, uf, gen.pick("Soja", "Soja", "Milho", "Milho", "Milho safrinha", "Trigo", null))));
        }

        ParityVectors.write("fertilization.json", Map.of("seed", SEED, "cases", cases));
        long ok = cases.stream().filter(c -> "ok".equals(((Map<?, ?>) c.get("expected")).get("status"))).count();
        assertThat(cases).hasSizeGreaterThan(2000);
        assertThat(ok).isEqualTo(cases.size());
    }
}
