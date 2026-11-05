package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

/**
 * Vetores do tipo {@code JavaDecimal} do app: cada operação do BigDecimal que o
 * domínio usa, com o resultado do próprio Java (valor e escala). Casos de borda
 * fixos mais entradas aleatórias com semente fixa.
 */
class JavaDecimalVectorsTest {

    private static final long SEED = 20261105L;

    private static final String[] EDGES = {
            "0", "0.0", "0.00", "1", "-1", "0.5", "0.05", "2.5", "2.50", "-2.5", "4.85", "4.75", "0.375", "0.37499999",
            "3.5294", "10", "100", "1E+2", "1.5E+3", "0.0000001", "123456789.123456789", "9999999999999999",
            "9.999999999999999", "99.99999999999999", "0.1", "0.3", "7", "3", "6", "0.02", "1.18", "45.16129032258064516",
            "-0.001", "-0.005", "1234567.891"
    };

    @Test
    void writeVectors() throws IOException {
        Random random = new Random(SEED);
        List<String> pool = new ArrayList<>(List.of(EDGES));
        for (int i = 0; i < 140; i++) {
            pool.add(randomDecimal(random));
        }

        List<Map<String, Object>> cases = new ArrayList<>();
        for (String a : pool) {
            cases.addAll(unary(a));
        }
        List<String> pairs = new ArrayList<>(List.of(EDGES));
        for (int i = 0; i < 160; i++) {
            pairs.add(randomDecimal(random));
        }
        for (int i = 0; i < pairs.size(); i++) {
            for (int j = 0; j < 6; j++) {
                String b = j == 0 ? pairs.get((i + 1) % pairs.size()) : pairs.get(random.nextInt(pairs.size()));
                cases.addAll(binary(pairs.get(i), b));
            }
        }
        ParityVectors.write("java_decimal.json", Map.of("seed", SEED, "cases", cases));
        assertThat(cases).hasSizeGreaterThan(2000);
    }

    private static String randomDecimal(Random random) {
        int intDigits = random.nextInt(8);
        int fracDigits = random.nextInt(9);
        StringBuilder text = new StringBuilder();
        if (random.nextInt(8) == 0) {
            text.append('-');
        }
        text.append(intDigits == 0 ? "0" : String.valueOf(1 + random.nextInt(9)));
        for (int i = 1; i < intDigits; i++) {
            text.append(random.nextInt(10));
        }
        if (fracDigits > 0) {
            text.append('.');
            for (int i = 0; i < fracDigits; i++) {
                text.append(random.nextInt(10));
            }
        }
        return text.toString();
    }

    private static List<Map<String, Object>> unary(String a) {
        BigDecimal x = new BigDecimal(a);
        List<Map<String, Object>> out = new ArrayList<>();
        out.add(one("parse", a, null, x.toString(), x.scale()));
        out.add(one("toPlainString", a, null, x.toPlainString(), null));
        out.add(one("stripTrailingZeros", a, null, x.stripTrailingZeros().toString(), x.stripTrailingZeros().scale()));
        out.add(one("signum", a, null, String.valueOf(x.signum()), null));
        out.add(one("abs", a, null, x.abs().toString(), x.abs().scale()));
        out.add(one("negate", a, null, x.negate().toString(), x.negate().scale()));
        out.add(one("toBigInteger", a, null, x.toBigInteger().toString(), null));
        for (int n = 1; n <= 3; n++) {
            BigDecimal moved = x.movePointRight(n);
            out.add(one("movePointRight", a, String.valueOf(n), moved.toString(), moved.scale()));
        }
        for (int scale : new int[] {0, 1, 2, 3, 4, 6, 10}) {
            for (RoundingMode mode : new RoundingMode[] {RoundingMode.HALF_EVEN, RoundingMode.HALF_UP}) {
                BigDecimal r = x.setScale(scale, mode);
                out.add(one("setScale:" + mode.name() + ":" + scale, a, null, r.toString(), r.scale()));
            }
        }
        return out;
    }

    private static List<Map<String, Object>> binary(String a, String b) {
        BigDecimal x = new BigDecimal(a);
        BigDecimal y = new BigDecimal(b);
        List<Map<String, Object>> out = new ArrayList<>();
        out.add(one("add", a, b, x.add(y).toString(), x.add(y).scale()));
        out.add(one("subtract", a, b, x.subtract(y).toString(), x.subtract(y).scale()));
        out.add(one("multiply", a, b, x.multiply(y).toString(), x.multiply(y).scale()));
        out.add(one("compareTo", a, b, String.valueOf(x.compareTo(y)), null));
        out.add(one("max", a, b, x.max(y).toString(), x.max(y).scale()));
        out.add(one("min", a, b, x.min(y).toString(), x.min(y).scale()));
        out.add(attempt("divideDecimal64", a, b, () -> x.divide(y, MathContext.DECIMAL64)));
        out.add(attempt("divideExact", a, b, () -> x.divide(y)));
        return out;
    }

    private static Map<String, Object> attempt(String op, String a, String b, Supplier<BigDecimal> call) {
        try {
            BigDecimal result = call.get();
            return one(op, a, b, result.toString(), result.scale());
        } catch (ArithmeticException e) {
            Map<String, Object> failed = one(op, a, b, null, null);
            failed.put("error", "ArithmeticException");
            return failed;
        }
    }

    private static Map<String, Object> one(String op, String a, String b, String result, Integer scale) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("op", op);
        entry.put("a", a);
        if (b != null) {
            entry.put("b", b);
        }
        entry.put("result", result);
        if (scale != null) {
            entry.put("scale", scale);
        }
        return entry;
    }
}
