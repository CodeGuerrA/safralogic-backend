package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.parity.CalculatorHarness.Gen;

/**
 * Vetores da interpretação do laudo pelos quatro manuais regionais: todas as
 * culturas em todas as regiões, camadas de superfície e de subsolo, extratores,
 * argila, unidades da MO, S pela média (Cerrado), Mehlich-3 convertido (RS e SC)
 * e entradas aleatórias com semente fixa.
 */
class InterpretationVectorsTest {

    private static final long SEED = 20261110L;
    private static final String[] UFS = {"RS", "SP", "MG", "GO", "AM", null};

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return m;
    }

    private static Map<String, Object> layer(Gen gen, String uf) {
        Map<String, Object> request = map("uf", uf);
        if (gen.chance(0.9)) {
            request.put("depthFromCm", gen.pick(0, 0, 0, 20, 40));
        }
        List<String> crops = new ArrayList<>();
        for (FieldCrop crop : FieldCrop.values()) {
            crops.add(crop.getLabel());
            crops.addAll(crop.getNames());
        }
        crops.add("quinoa");
        crops.add("  ");
        if (gen.chance(0.8)) {
            request.put("crop", gen.pick(crops));
        }
        if (gen.chance(0.95)) {
            request.put("calcium", gen.dec(0, 9, 2));
        }
        if (gen.chance(0.95)) {
            request.put("magnesium", gen.dec(0, 4, 2));
        }
        if (gen.chance(0.95)) {
            request.put("potassium", gen.dec(0, 0.8, gen.pick(2, 3, 4)));
        }
        if (gen.chance(0.3)) {
            request.put("sodium", gen.dec(0, 0.3, 2));
        }
        if (gen.chance(0.6)) {
            request.put("aluminum", gen.dec(0, 2.5, 1));
        }
        if (gen.chance(0.95)) {
            request.put("potentialAcidity", gen.dec(0, 14, 1));
        }
        Map<String, Object> printed = new LinkedHashMap<>();
        if (gen.chance(0.4)) {
            printed.put("POTASSIUM", map("value", gen.dec(10, 300, 0), "unit", "MG_DM3"));
        }
        if (gen.chance(0.2)) {
            printed.put("CALCIUM", map("value", gen.dec(1, 90, 0), "unit", "MMOLC_DM3"));
            printed.put("MAGNESIUM", map("value", gen.dec(1, 40, 0), "unit", "MMOLC_DM3"));
        }
        if (!printed.isEmpty()) {
            request.put("printed", printed);
        }
        Map<String, Object> extended = new LinkedHashMap<>();
        if (gen.chance(0.8)) {
            extended.put("clayPercent", gen.dec(0, 90, gen.random.nextInt(2)));
        }
        if (gen.chance(0.8)) {
            extended.put("phosphorus", gen.dec(0, 60, 1));
            extended.put("phosphorusMethod", gen.pick("RESIN", "MEHLICH_1", "MEHLICH_3", "BRAY_1", "OTHER", "UNKNOWN", "MEHLICH_1", "MEHLICH_3"));
        }
        if (gen.chance(0.6)) {
            extended.put("potassiumMethod", gen.pick("MEHLICH_1", "MEHLICH_1", "UNKNOWN", "RESIN", "OTHER"));
        }
        if (gen.chance(0.7)) {
            extended.put("organicMatter", gen.dec(0, 8, 1));
            extended.put("organicMatterUnit", gen.pick("PERCENT", "G_DM3", "DAG_KG", "G_KG"));
        }
        if (gen.chance(0.7)) {
            extended.put("sulfur", gen.dec(0, 14, 1));
        }
        if (gen.chance(0.6)) {
            extended.put("subsoilSulfur", gen.dec(0, 14, 1));
        }
        for (String micro : new String[] {"boron", "copper", "iron", "manganese", "zinc"}) {
            if (gen.chance(0.6)) {
                extended.put(micro, gen.dec(0, micro.equals("iron") ? 60 : 8, 2));
            }
        }
        if (!extended.isEmpty()) {
            request.put("extended", extended);
        }
        return request;
    }

    @Test
    void writeVectors() throws IOException {
        CalculatorHarness harness = new CalculatorHarness();
        Gen gen = new Gen(SEED);
        List<Map<String, Object>> cases = new ArrayList<>();
        int n = 0;
        // laudo típico, sem extended, em cada região e profundidade
        for (String uf : UFS) {
            for (Object depth : new Object[] {null, 0, 20, 40}) {
                cases.add(harness.run("interpretation-basic-" + n++, "interpretation", map("uf", uf,
                        "depthFromCm", depth, "calcium", "2.5", "magnesium", "1.2", "potassium", "0.3",
                        "aluminum", "0.4", "potentialAcidity", "6.0", "crop", "Soja")));
            }
        }
        // todas as culturas em todas as regiões com P, K, argila e MO informados
        for (String uf : UFS) {
            List<String> names = new ArrayList<>();
            for (FieldCrop crop : FieldCrop.values()) {
                names.add(crop.getLabel());
            }
            names.add("quinoa");
            for (String crop : names) {
                for (String method : new String[] {"MEHLICH_1", "RESIN", "MEHLICH_3"}) {
                    cases.add(harness.run("interpretation-crop-" + n++, "interpretation", map("uf", uf,
                            "depthFromCm", 0, "crop", crop, "calcium", "3.1", "magnesium", "0.9", "potassium", "0.18",
                            "potentialAcidity", "5.2", "aluminum", "0.2",
                            "extended", map("clayPercent", "42", "phosphorus", "9.5", "phosphorusMethod", method,
                                    "potassiumMethod", "MEHLICH_1", "organicMatter", "3.2",
                                    "organicMatterUnit", "PERCENT", "sulfur", "6", "subsoilSulfur", "9",
                                    "boron", "0.3", "copper", "0.6", "iron", "20", "manganese", "4", "zinc", "1.1"))));
                }
            }
        }
        // sem teores e sem região
        cases.add(harness.run("interpretation-empty", "interpretation", map("uf", "GO")));
        cases.add(harness.run("interpretation-empty-no-region", "interpretation", map()));
        cases.add(harness.run("interpretation-zero-cec", "interpretation", map("uf", "RS", "depthFromCm", 0,
                "calcium", "0", "magnesium", "0", "potassium", "0", "potentialAcidity", "0", "crop", "milho")));
        for (int i = 0; i < 1200; i++) {
            cases.add(harness.run("interpretation-random-" + i, "interpretation", layer(gen, gen.pick(UFS))));
        }

        ParityVectors.write("interpretation.json", Map.of("seed", SEED, "cases", cases));
        long ok = cases.stream().filter(c -> "ok".equals(((Map<?, ?>) c.get("expected")).get("status"))).count();
        assertThat(cases).hasSizeGreaterThan(1500);
        assertThat(ok).isEqualTo(cases.size());
    }
}
