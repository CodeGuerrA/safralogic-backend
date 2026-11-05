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
 * Vetores dos índices do complexo sortivo e do balanço de cátions: casos dos
 * testes unitários, bordas (divisor zero, CTC zero, mmolc, sem Al, sódio) e
 * entradas aleatórias com semente fixa.
 */
class IndicesVectorsTest {

    private static final long SEED = 20261107L;

    private static Map<String, Object> sample(String ca, String mg, String k, String na, String al, String hAl,
            String unit) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("calcium", ca);
        s.put("magnesium", mg);
        s.put("potassium", k);
        if (na != null) {
            s.put("sodium", na);
        }
        if (al != null) {
            s.put("aluminum", al);
        }
        s.put("potentialAcidity", hAl);
        s.put("unit", unit);
        return s;
    }

    @Test
    void writeVectors() throws IOException {
        CalculatorHarness harness = new CalculatorHarness();
        Gen gen = new Gen(SEED);
        List<Map<String, Object>> cases = new ArrayList<>();
        List<Map<String, Object>> handmade = new ArrayList<>();
        handmade.add(sample("2.5", "1.2", "0.3", null, "0.4", "6.0", "CMOLC_DM3"));
        handmade.add(sample("25", "12", "3", null, "4", "60", "MMOLC_DM3"));
        handmade.add(sample("0", "0", "0", null, null, "0", "CMOLC_DM3"));
        handmade.add(sample("2.5", "0", "0.3", null, "0.4", "6.0", "CMOLC_DM3"));
        handmade.add(sample("2.5", "1.2", "0", null, "0.4", "6.0", "CMOLC_DM3"));
        handmade.add(sample("2.5", "0", "0", null, "0.4", "6.0", "CMOLC_DM3"));
        handmade.add(sample("2.5", "1.2", "0.3", "0.1", null, "6.0", "CMOLC_DM3"));
        handmade.add(sample("1.0", "0.5", "0.1", "0.3", "0", "1.0", "CMOLC_DM3"));
        handmade.add(sample("0.5", "0.2", "0.05", "0.5", "3.0", "2.0", "CMOLC_DM3"));
        handmade.add(sample("4.5", "1.5", "0.35", "0.2", "0.1", "3.1", "CMOLC_DM3"));
        handmade.add(sample("2.5", "1.2", "0.3", null, "0.4", "-1", "CMOLC_DM3"));
        handmade.add(sample("2.5", "1.2", "0.3", "-0.1", "0.4", "6.0", "CMOLC_DM3"));
        Map<String, Object> missing = sample("2.5", "1.2", "0.3", null, "0.4", "6.0", "CMOLC_DM3");
        missing.remove("calcium");
        missing.remove("unit");
        handmade.add(missing);
        handmade.add(sample("2.50", "1.20", "0.30", "0.00", "0.40", "6.00", "CMOLC_DM3"));
        handmade.add(sample("12345.678", "0.001", "0.0001", null, "99.9", "0.5", "CMOLC_DM3"));
        int index = 0;
        for (Map<String, Object> request : handmade) {
            cases.add(harness.run("indices-manual-" + index, "soil-fertility-indices", request));
            cases.add(harness.run("balance-manual-" + index, "cation-balance", request));
            index++;
        }
        for (int i = 0; i < 300; i++) {
            Map<String, Object> request = gen.soilSample(false);
            cases.add(harness.run("indices-random-" + i, "soil-fertility-indices", request));
            cases.add(harness.run("balance-random-" + i, "cation-balance", request));
        }
        ParityVectors.write("indices.json", Map.of("seed", SEED, "cases", cases));
        assertThat(cases).hasSizeGreaterThan(600);
        long ok = cases.stream().filter(c -> "ok".equals(((Map<?, ?>) c.get("expected")).get("status"))).count();
        assertThat(ok).isGreaterThan(500);
    }
}
