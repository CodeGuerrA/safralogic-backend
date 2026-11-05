package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;

/** Vetores de {@code AgronomicFormat} (texto da fita) e {@code AgronomicRounding} para o app. */
class AgronomicFormatVectorsTest {

    private static final long SEED = 20261106L;
    private static final String[] EDGES = {
            "0", "0.5", "0.375", "0.37499999", "0.3749996", "2.5", "3.5294", "3.53", "-0.001", "-0.004", "-0.005",
            "-1234.5678", "1234567.891", "1000", "999.995", "0.045", "0.0449999", "100", "1E+2", "45.16129032258064516",
            "0.00000001", "12345678901234.5", "1.10", "0.10", "7"
    };

    @Test
    void writeVectors() throws IOException {
        Random random = new Random(SEED);
        List<String> values = new ArrayList<>(List.of(EDGES));
        for (int i = 0; i < 300; i++) {
            StringBuilder text = new StringBuilder(random.nextInt(6) == 0 ? "-" : "");
            text.append(random.nextInt(100000)).append('.');
            int fraction = 1 + random.nextInt(14);
            for (int d = 0; d < fraction; d++) {
                text.append(random.nextInt(10));
            }
            values.add(text.toString());
        }
        List<Map<String, Object>> cases = new ArrayList<>();
        for (String text : values) {
            BigDecimal value = new BigDecimal(text);
            cases.add(entry("operand", text, null, AgronomicFormat.operand(value)));
            for (int scale = 0; scale <= 4; scale++) {
                cases.add(entry("result", text, scale, AgronomicFormat.result(value, scale)));
                cases.add(entry("rounded", text, scale, AgronomicFormat.rounded(value, scale)));
                cases.add(entry("round", text, scale, AgronomicRounding.round(value, scale).toString()));
            }
        }
        ParityVectors.write("agronomic_format.json", Map.of("seed", SEED, "cases", cases));
        assertThat(cases).hasSizeGreaterThan(2000);
    }

    private static Map<String, Object> entry(String op, String value, Integer scale, String result) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("op", op);
        entry.put("value", value);
        if (scale != null) {
            entry.put("scale", scale);
        }
        entry.put("result", result);
        return entry;
    }
}
