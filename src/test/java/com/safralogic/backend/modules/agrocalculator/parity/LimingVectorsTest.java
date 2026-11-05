package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.parity.CalculatorHarness.Gen;

/**
 * Vetores da calagem (saturação por bases, SMP e Al/Ca+Mg), das listas de
 * culturas, das regiões e do preenchimento por cultura. Casos dos testes
 * unitários (exemplos das fontes) e aleatórios com semente fixa por faixa válida.
 */
class LimingVectorsTest {

    private static final long SEED = 20261108L;

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return m;
    }

    /** Amostra com SB 4,0 e H+Al 6,0: T 10,0 e V1 40% (CT 33 nos testes do backend). */
    private static Map<String, Object> baseSample() {
        return map("calcium", "2.5", "magnesium", "1.2", "potassium", "0.3", "aluminum", "0.4",
                "potentialAcidity", "6.0", "unit", "CMOLC_DM3");
    }

    @Test
    void writeVectors() throws IOException {
        CalculatorHarness harness = new CalculatorHarness();
        Gen gen = new Gen(SEED);
        List<Map<String, Object>> cases = new ArrayList<>();
        int n = 0;

        // ---- saturação por bases (Circular Técnica 33)
        for (String[] c : new String[][] {{"70", "100", null}, {"70", "85", null}, {"50", "100", null},
                {"35", "100", null}, {"70", "100", "12.5"}, {"70", "0", null}, {"101", "100", null},
                {"70", "200", "3"}, {"70", "201", null}, {"0", "100", null}, {"100", "100", null}}) {
            cases.add(harness.run("liming-manual-" + n++, "liming",
                    map("sample", baseSample(), "targetBaseSaturation", c[0], "limestonePrnt", c[1],
                            "areaHectares", c[2])));
        }
        // exemplo da 5ª Aproximação: NC 3 t/ha, 30 cm, PRNT 80 -> 5,625
        cases.add(harness.run("liming-manual-application", "liming", map("sample", baseSample(),
                "targetBaseSaturation", "70", "limestonePrnt", "80",
                "application", map("incorporationDepthCm", "30", "coveredSurfacePercent", "100"))));
        cases.add(harness.run("liming-manual-price", "liming", map("sample", baseSample(),
                "targetBaseSaturation", "70", "limestonePrnt", "85", "areaHectares", "10",
                "price", map("pricePerTon", "180.00", "freightPerTon", "20.00"), "stateUf", "RS")));
        cases.add(harness.run("liming-manual-freight-only", "liming", map("sample", baseSample(),
                "targetBaseSaturation", "70", "limestonePrnt", "85", "price", map("freightPerTon", "20"))));
        for (int i = 0; i < 400; i++) {
            Map<String, Object> request = map("sample", gen.soilSample(false),
                    "targetBaseSaturation", gen.chance(0.5) ? String.valueOf(20 + gen.random.nextInt(70)) : gen.dec(20, 90, 1),
                    "limestonePrnt", gen.chance(0.4) ? String.valueOf(40 + gen.random.nextInt(100)) : gen.dec(40, 140, 2));
            gen.maybeArea(request);
            gen.maybeApplication(request);
            gen.maybeUf(request);
            gen.maybePrice(request);
            cases.add(harness.run("liming-random-" + i, "liming", request));
        }

        // ---- índice SMP (Manual RS/SC, 2016)
        n = 0;
        for (String smp : new String[] {"3.0", "4.0", "4.4", "4.45", "4.5", "5.0", "5.7", "5.75", "6.0", "6.3",
                "6.35", "6.4", "7.0", "7.05", "7.1", "7.15", "7.2", "8.0", "2.9", "8.1", "5.65", "5.55"}) {
            for (String ph : new String[] {"PH_5_5", "PH_6_0", "PH_6_5"}) {
                cases.add(harness.run("smp-manual-" + n++, "liming-smp",
                        map("smpIndex", smp, "targetPh", ph, "limestonePrnt", "100")));
            }
        }
        cases.add(harness.run("smp-manual-prnt-85", "liming-smp",
                map("smpIndex", "5.7", "targetPh", "PH_6_0", "limestonePrnt", "85", "areaHectares", "50", "stateUf", "RS")));
        cases.add(harness.run("smp-manual-prnt-138", "liming-smp",
                map("smpIndex", "5.2", "targetPh", "PH_6_5", "limestonePrnt", "138")));
        cases.add(harness.run("smp-manual-prnt-96", "liming-smp",
                map("smpIndex", "5.4", "targetPh", "PH_5_5", "limestonePrnt", "96")));
        cases.add(harness.run("smp-manual-depth-30", "liming-smp", map("smpIndex", "5.7", "targetPh", "PH_6_0",
                "limestonePrnt", "100", "application", map("incorporationDepthCm", "30"))));
        cases.add(harness.run("smp-manual-no-till", "liming-smp", map("smpIndex", "5.7", "targetPh", "PH_6_0",
                "limestonePrnt", "100", "application", map("incorporationDepthCm", "10"))));
        for (String ph : new String[] {"PH_5_5", "PH_6_0", "PH_6_5"}) {
            cases.add(harness.run("smp-lowbuffer-" + ph, "liming-smp", map("smpIndex", "6.5", "targetPh", ph,
                    "limestonePrnt", "90", "organicMatterPercent", "1.5", "aluminum", "0.4", "areaHectares", "20")));
            cases.add(harness.run("smp-lowbuffer-negative-" + ph, "liming-smp", map("smpIndex", "6.8", "targetPh", ph,
                    "limestonePrnt", "100", "organicMatterPercent", "0", "aluminum", "0")));
            cases.add(harness.run("smp-lowbuffer-mmolc-" + ph, "liming-smp", map("smpIndex", "6.4", "targetPh", ph,
                    "limestonePrnt", "100", "organicMatterPercent", "2", "aluminum", "5", "aluminumUnit", "MMOLC_DM3",
                    "application", map("incorporationDepthCm", "30", "coveredSurfacePercent", "50"))));
        }
        cases.add(harness.run("smp-invalid-prnt", "liming-smp", map("smpIndex", "5.7", "targetPh", "PH_6_0",
                "limestonePrnt", "0")));
        cases.add(harness.run("smp-invalid-missing", "liming-smp", map("limestonePrnt", "100")));
        cases.add(harness.run("smp-invalid-negative-om", "liming-smp", map("smpIndex", "6.5", "targetPh", "PH_6_0",
                "limestonePrnt", "100", "organicMatterPercent", "-1", "aluminum", "-0.1")));
        for (int i = 0; i < 400; i++) {
            Map<String, Object> request = map("smpIndex", gen.chance(0.7) ? gen.dec(3.8, 7.6, 1) : gen.dec(3.0, 8.0, 2),
                    "targetPh", gen.pick("PH_5_5", "PH_6_0", "PH_6_5"),
                    "limestonePrnt", gen.chance(0.4) ? String.valueOf(40 + gen.random.nextInt(100)) : gen.dec(40, 140, 2));
            gen.maybeArea(request);
            gen.maybeApplication(request);
            gen.maybeUf(request);
            gen.maybePrice(request);
            if (gen.chance(0.5)) {
                request.put("organicMatterPercent", gen.dec(0, 8, 1));
                request.put("aluminum", gen.dec(0, 2, 1));
                if (gen.chance(0.3)) {
                    request.put("aluminumUnit", "MMOLC_DM3");
                }
            }
            cases.add(harness.run("smp-random-" + i, "liming-smp", request));
        }

        // ---- Al e Ca+Mg (5ª Aproximação, CFSEMG, 1999)
        n = 0;
        // exemplo resolvido do cafeeiro: argila 60%, P-rem 9,4 mg/L -> NC 4,94 e 4,92 t/ha
        Map<String, Object> coffeeSample = map("calcium", "0.5", "magnesium", "0.2", "potassium", "0.1",
                "aluminum", "1.2", "potentialAcidity", "7.0", "unit", "CMOLC_DM3");
        cases.add(harness.run("acm-manual-coffee-prem", "liming-aluminum-calcium-magnesium", map("sample", coffeeSample,
                "remainingPhosphorus", "9.4", "maxAluminumSaturation", "25", "requiredCalciumMagnesium", "3.5",
                "limestonePrnt", "100")));
        cases.add(harness.run("acm-manual-coffee-clay", "liming-aluminum-calcium-magnesium", map("sample", coffeeSample,
                "clayContent", "60", "clayUnit", "PERCENT", "maxAluminumSaturation", "25",
                "requiredCalciumMagnesium", "3.5", "limestonePrnt", "100")));
        cases.add(harness.run("acm-manual-crop-coffee", "liming-aluminum-calcium-magnesium", map("sample", coffeeSample,
                "clayContent", "600", "clayUnit", "G_KG", "crop", "COFFEE", "limestonePrnt", "90",
                "areaHectares", "12", "stateUf", "MG")));
        cases.add(harness.run("acm-manual-missing-y", "liming-aluminum-calcium-magnesium", map("sample", coffeeSample,
                "crop", "COFFEE", "limestonePrnt", "90")));
        Map<String, Object> noAluminum = baseSample();
        noAluminum.remove("aluminum");
        cases.add(harness.run("acm-manual-no-aluminum", "liming-aluminum-calcium-magnesium", map("sample", noAluminum,
                "clayContent", "30", "crop", "COFFEE", "limestonePrnt", "90")));
        cases.add(harness.run("acm-manual-no-x", "liming-aluminum-calcium-magnesium", map("sample", coffeeSample,
                "clayContent", "30", "limestonePrnt", "90")));
        for (LimingCrop crop : LimingCrop.values()) {
            cases.add(harness.run("acm-crop-" + crop.name(), "liming-aluminum-calcium-magnesium", map(
                    "sample", map("calcium", "0.3", "magnesium", "0.1", "potassium", "0.05", "aluminum", "2.5",
                            "potentialAcidity", "9", "unit", "CMOLC_DM3"),
                    "remainingPhosphorus", "8", "crop", crop.name(), "limestonePrnt", "80", "areaHectares", "10")));
        }
        for (int i = 0; i < 400; i++) {
            Map<String, Object> request = map("sample", gen.soilSample(true),
                    "limestonePrnt", gen.chance(0.4) ? String.valueOf(40 + gen.random.nextInt(100)) : gen.dec(40, 140, 2));
            if (gen.chance(0.5)) {
                request.put("remainingPhosphorus", gen.dec(0, 60, 1));
            }
            if (gen.chance(0.6)) {
                request.put("clayContent", gen.dec(0, 100, 0));
                request.put("clayUnit", gen.pick("PERCENT", "G_KG"));
            }
            if (gen.chance(0.5)) {
                request.put("crop", gen.pick(LimingCrop.values()).name());
            }
            if (gen.chance(0.5)) {
                request.put("maxAluminumSaturation", gen.dec(0, 50, 0));
            }
            if (gen.chance(0.5) || !request.containsKey("crop")) {
                // sem cultura nem X o método não roda: só 4% dos casos testam essa recusa
                if (request.containsKey("crop") || !gen.chance(0.04)) {
                    request.put("requiredCalciumMagnesium", gen.dec(0.5, 5, 1));
                }
            }
            if (!request.containsKey("remainingPhosphorus") && !request.containsKey("clayContent") && !gen.chance(0.04)) {
                request.put("clayContent", gen.dec(0, 100, 0));
            }
            gen.maybeArea(request);
            gen.maybeApplication(request);
            gen.maybeUf(request);
            gen.maybePrice(request);
            cases.add(harness.run("acm-random-" + i, "liming-aluminum-calcium-magnesium", request));
        }

        // ---- consultas: regiões, listas de culturas e preenchimento por cultura
        n = 0;
        for (String uf : new String[] {"RS", "SC", "SP", "MG", "GO", "DF", "MT", "MS", "TO", "BA", "MA", "PI", "PR",
                "RJ", "xx", "sp", " mg ", "rs", "", " "}) {
            cases.add(harness.run("region-" + n++, "get:regions", map("uf", uf)));
        }
        cases.add(harness.run("region-null", "get:regions", map()));
        cases.add(harness.run("liming-crops", "get:liming-crops", map()));
        cases.add(harness.run("gypsum-boletim-100-crops", "get:gypsum-boletim-100-crops", map()));
        List<String> cropTexts = new ArrayList<>(List.of("Soja", " SOJA ", "Feijão", "Cana-de-açúcar", "cana de acucar",
                "Maçã", "MAÇÃ", "Algodão", "aveia", "arroz", "Arroz irrigado", "milho  safrinha", "Erva-mate",
                "quinoa", "", "  ", "Café", "limão", "Batata inglesa", "tabaco"));
        for (FieldCrop crop : FieldCrop.values()) {
            cropTexts.add(crop.getLabel());
            cropTexts.addAll(crop.getNames());
        }
        n = 0;
        for (String uf : new String[] {"RS", "SP", "MG", "GO", "AM", null}) {
            for (String crop : cropTexts) {
                cases.add(harness.run("crop-defaults-" + n++, "get:crop-defaults", map("uf", uf, "crop", crop)));
            }
            cases.add(harness.run("crop-defaults-null-" + n++, "get:crop-defaults", map("uf", uf)));
        }

        ParityVectors.write("liming.json", Map.of("seed", SEED, "cases", cases));
        long ok = cases.stream().filter(c -> "ok".equals(((Map<?, ?>) c.get("expected")).get("status"))).count();
        assertThat(cases).hasSizeGreaterThan(1500);
        assertThat(ok).isGreaterThan(1200);
    }
}
