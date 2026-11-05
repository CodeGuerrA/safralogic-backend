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
 * Vetores do gesso agrícola (Circular Técnica 32 e Boletim 100): exemplos das
 * fontes, indicações (alumínio, cálcio em cmolc e mmolc, indeterminada), as
 * quatro culturas do Boletim 100, recusas e entradas aleatórias com semente fixa.
 */
class GypsumVectorsTest {

    private static final long SEED = 20261109L;

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return m;
    }

    @Test
    void writeVectors() throws IOException {
        CalculatorHarness harness = new CalculatorHarness();
        Gen gen = new Gen(SEED);
        List<Map<String, Object>> cases = new ArrayList<>();
        int n = 0;

        // ---- Circular Técnica 32
        String[][] ct32 = {{"35", "PERCENT", "ANNUAL", null, null}, {"35", "PERCENT", "PERENNIAL", null, null},
                {"350", "G_KG", "ANNUAL", null, null}, {"35", "PERCENT", "ANNUAL", "25", "1.0"},
                {"35", "PERCENT", "ANNUAL", "10", "0.3"}, {"35", "PERCENT", "ANNUAL", "10", "1.0"},
                {"35", "PERCENT", "ANNUAL", "20", "0.5"}, {"35", "PERCENT", "ANNUAL", "20.1", null},
                {"35", "PERCENT", "ANNUAL", null, "0.49"}, {"0", "PERCENT", "ANNUAL", null, null},
                {"-1", "PERCENT", "ANNUAL", null, null}, {"33.3", "PERCENT", "PERENNIAL", "5", "2"}};
        for (String[] c : ct32) {
            for (String area : new String[] {null, "120.5"}) {
                cases.add(harness.run("gypsum-manual-" + n++, "gypsum", map("clayContent", c[0], "clayUnit", c[1],
                        "cropCycleType", c[2], "subsurfaceAluminumSaturation", c[3], "subsurfaceCalcium", c[4],
                        "calciumUnit", "CMOLC_DM3", "areaHectares", area, "stateUf", "GO")));
            }
        }
        cases.add(harness.run("gypsum-manual-mmolc", "gypsum", map("clayContent", "35", "clayUnit", "PERCENT",
                "cropCycleType", "ANNUAL", "subsurfaceCalcium", "3", "calciumUnit", "MMOLC_DM3")));
        cases.add(harness.run("gypsum-manual-price", "gypsum", map("clayContent", "35", "clayUnit", "PERCENT",
                "cropCycleType", "ANNUAL", "areaHectares", "10", "stateUf", "SP",
                "price", map("pricePerTon", "120.50", "freightPerTon", "15.00"))));
        cases.add(harness.run("gypsum-invalid-missing", "gypsum", map("clayUnit", "PERCENT")));
        for (int i = 0; i < 400; i++) {
            Map<String, Object> request = map("clayContent", gen.dec(0, 90, gen.random.nextInt(3)),
                    "clayUnit", gen.pick("PERCENT", "G_KG"), "cropCycleType", gen.pick("ANNUAL", "PERENNIAL"));
            if (request.get("clayUnit").equals("G_KG")) {
                request.put("clayContent", gen.dec(0, 900, gen.random.nextInt(3)));
            }
            if (gen.chance(0.6)) {
                request.put("subsurfaceAluminumSaturation", gen.dec(0, 100, 1));
            }
            if (gen.chance(0.6)) {
                request.put("subsurfaceCalcium", gen.dec(0, 3, 2));
                request.put("calciumUnit", gen.pick("CMOLC_DM3", "MMOLC_DM3"));
            }
            gen.maybeArea(request);
            gen.maybeUf(request);
            gen.maybePrice(request);
            cases.add(harness.run("gypsum-random-" + i, "gypsum", request));
        }

        // ---- Boletim 100 (IAC)
        n = 0;
        String[] crops = {null, "GENERAL", "SUGARCANE", "COFFEE", "ALFALFA_GROUP_I_LEGUMES"};
        for (String crop : crops) {
            for (String[] c : new String[][] {{"600", "G_KG", null, null}, {"35", "PERCENT", "45", null},
                    {"35", "PERCENT", "40", "4"}, {"35", "PERCENT", "50", null}, {"35", "PERCENT", "51", null},
                    {"353", "G_KG", null, "3.9"}, {"353", "G_KG", null, "4.0"}, {"35", "PERCENT", "30", "5"},
                    {"0", "G_KG", null, null}, {"353.5", "G_KG", "10", "20"}}) {
                for (String calciumUnit : new String[] {"MMOLC_DM3", "CMOLC_DM3"}) {
                    cases.add(harness.run("boletim100-manual-" + n++, "gypsum-boletim-100", map("clayContent", c[0],
                            "clayUnit", c[1], "crop", crop, "subsurfaceAluminumSaturation", c[2],
                            "subsurfaceCalcium", c[3], "calciumUnit", calciumUnit, "areaHectares", "3.5",
                            "stateUf", "SP")));
                }
            }
        }
        cases.add(harness.run("boletim100-invalid-missing", "gypsum-boletim-100", map("clayContent", "10")));
        cases.add(harness.run("boletim100-negative-clay", "gypsum-boletim-100", map("clayContent", "-5",
                "clayUnit", "G_KG")));
        for (int i = 0; i < 400; i++) {
            Map<String, Object> request = map("clayUnit", gen.pick("PERCENT", "G_KG"));
            request.put("clayContent", request.get("clayUnit").equals("G_KG") ? gen.dec(0, 900, gen.random.nextInt(3))
                    : gen.dec(0, 90, gen.random.nextInt(3)));
            if (gen.chance(0.7)) {
                request.put("crop", gen.pick("GENERAL", "SUGARCANE", "COFFEE", "ALFALFA_GROUP_I_LEGUMES"));
            }
            if (gen.chance(0.6)) {
                request.put("subsurfaceAluminumSaturation", gen.dec(0, 100, 1));
            }
            if (gen.chance(0.6)) {
                request.put("subsurfaceCalcium", gen.dec(0, 8, 1));
                request.put("calciumUnit", gen.pick("CMOLC_DM3", "MMOLC_DM3"));
            }
            gen.maybeArea(request);
            gen.maybeUf(request);
            gen.maybePrice(request);
            cases.add(harness.run("boletim100-random-" + i, "gypsum-boletim-100", request));
        }

        ParityVectors.write("gypsum.json", Map.of("seed", SEED, "cases", cases));
        long ok = cases.stream().filter(c -> "ok".equals(((Map<?, ?>) c.get("expected")).get("status"))).count();
        assertThat(cases).hasSizeGreaterThan(800);
        assertThat(ok).isGreaterThan(700);
    }
}
