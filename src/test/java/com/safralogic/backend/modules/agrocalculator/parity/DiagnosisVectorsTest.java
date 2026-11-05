package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.service.GenerateSoilDiagnosisService;
import com.safralogic.backend.modules.agrocalculator.application.service.SaveSoilCalculationService;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilDiagnosis;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.agrocalculator.parity.CalculatorHarness.Gen;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

/**
 * Vetores do diagnóstico do laudo (GenerateSoilDiagnosisService): que cálculo rodar, com que
 * pedido, em que camada, e o que fica pendente. O serviço é o real; só a borda (banco e
 * gravação) é simulada, e cada gravação é registrada com o pedido que recebeu. Não há modelo
 * de IA no caminho (o módulo não usa ChatClient nem ChatModel).
 */
class DiagnosisVectorsTest {

    private static final long SEED = 20261112L;
    private static final String USER = "agronomo-1";

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                m.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return m;
    }

    private static BigDecimal dec(Object value) {
        return value == null ? null : new BigDecimal(value.toString());
    }

    private static Integer integer(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private static Long number(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toString();
    }

    // ---- como o pedido gravado é descrito (igual no Dart)
    private static Map<String, Object> describe(SoilSample s) {
        return map("calcium", text(s.calcium()), "magnesium", text(s.magnesium()), "potassium", text(s.potassium()),
                "sodium", text(s.sodium()), "aluminum", text(s.aluminum()), "potentialAcidity",
                text(s.potentialAcidity()), "unit", s.unit().name());
    }

    private static Map<String, Object> describe(LimeApplication a) {
        return map("incorporationDepthCm", text(a.incorporationDepthCm()), "coveredSurfacePercent",
                text(a.coveredSurfacePercent()));
    }

    private static Map<String, Object> describe(Object request) {
        if (request instanceof SoilSample sample) {
            return describe(sample);
        }
        if (request instanceof LimingRequirementDomainRequest r) {
            return map("sample", describe(r.sample()), "targetBaseSaturation", text(r.targetBaseSaturation()),
                    "limestonePrnt", text(r.limestonePrnt()), "areaHectares", text(r.areaHectares()),
                    "application", describe(r.application()));
        }
        if (request instanceof SmpLimingDomainRequest r) {
            return map("smpIndex", text(r.smpIndex()), "targetPh", r.targetPh().name(), "limestonePrnt",
                    text(r.limestonePrnt()), "areaHectares", text(r.areaHectares()), "application",
                    describe(r.application()));
        }
        if (request instanceof GypsumRequirementDomainRequest r) {
            return map("clayContent", text(r.clayContent()), "clayUnit", r.clayUnit().name(), "cropCycleType",
                    r.cropCycleType().name(), "subsurfaceAluminumSaturation", text(r.subsurfaceAluminumSaturation()),
                    "subsurfaceCalcium", text(r.subsurfaceCalcium()), "calciumUnit",
                    r.calciumUnit() == null ? null : r.calciumUnit().name(), "areaHectares", text(r.areaHectares()));
        }
        Boletim100GypsumDomainRequest r = (Boletim100GypsumDomainRequest) request;
        return map("clayContent", text(r.clayContent()), "clayUnit", r.clayUnit().name(), "crop",
                r.crop() == null ? null : r.crop().name(), "subsurfaceAluminumSaturation",
                text(r.subsurfaceAluminumSaturation()), "subsurfaceCalcium", text(r.subsurfaceCalcium()),
                "calciumUnit", r.calciumUnit() == null ? null : r.calciumUnit().name(), "areaHectares",
                text(r.areaHectares()));
    }

    private static final Map<String, String> METHODS = Map.of("saveFertilityIndices", "SOIL_FERTILITY_INDICES",
            "saveCationBalance", "CATION_BALANCE", "saveLiming", "LIMING_BASE_SATURATION", "saveSmpLiming",
            "LIMING_SMP_INDEX", "saveGypsum", "GYPSUM_CLAY_CONTENT", "saveBoletim100Gypsum", "GYPSUM_BOLETIM_100");

    @SuppressWarnings("unchecked")
    private static Map<String, Object> run(Map<String, Object> input) {
        Map<String, Object> report = (Map<String, Object>) input.get("report");
        List<Map<String, Object>> layerInputs = (List<Map<String, Object>>) input.get("layers");
        Map<String, Map<String, Object>> fieldInputs = (Map<String, Map<String, Object>>) input.get("fields");

        List<SoilAnalysisLayer> layers = new ArrayList<>();
        for (Map<String, Object> l : layerInputs) {
            layers.add(SoilAnalysisLayer.builder().id(number(l.get("id"))).soilAnalysisId(14L)
                    .rowIndex(integer(l.get("rowIndex"))).depthFromCm(integer(l.get("depthFromCm")))
                    .depthToCm(integer(l.get("depthToCm"))).sampleLabel((String) l.get("sampleLabel"))
                    .calcium(dec(l.get("calcium"))).magnesium(dec(l.get("magnesium")))
                    .potassium(dec(l.get("potassium"))).sodium(dec(l.get("sodium"))).aluminum(dec(l.get("aluminum")))
                    .potentialAcidity(dec(l.get("potentialAcidity"))).clayPercent(dec(l.get("clayPercent")))
                    .smpIndex(dec(l.get("smpIndex"))).fieldId(number(l.get("fieldId")))
                    .consistencyStatus(l.get("consistencyStatus") == null ? null
                            : ConsistencyStatus.valueOf((String) l.get("consistencyStatus")))
                    .build());
        }
        SoilAnalysisModuleFacade soilAnalysisFacade = mock(SoilAnalysisModuleFacade.class);
        FieldModuleFacade fieldFacade = mock(FieldModuleFacade.class);
        FarmModuleFacade farmFacade = mock(FarmModuleFacade.class);
        SoilCalculationDeletePort deletePort = mock(SoilCalculationDeletePort.class);
        when(soilAnalysisFacade.findById(14L, USER)).thenReturn(SoilAnalysis.builder().id(14L)
                .fieldId(number(report.get("fieldId"))).fileName("laudo.pdf").labName("AGROLAB").build());
        when(soilAnalysisFacade.listLayers(14L, USER)).thenReturn(layers);
        fieldInputs.forEach((id, f) -> {
            long farmId = 100 + Long.parseLong(id);
            when(fieldFacade.findFieldById(eq(Long.parseLong(id)), eq(USER))).thenReturn(Field.builder()
                    .id(Long.parseLong(id)).farmId(farmId).area(dec(f.get("area"))).currentCrop((String) f.get("crop"))
                    .build());
            when(farmFacade.findFarmById(eq(farmId), eq(USER))).thenReturn(Farm.builder().id(farmId)
                    .state((String) f.get("uf")).build());
        });
        List<Map<String, Object>> calls = new ArrayList<>();
        long[] sequence = {0};
        SaveSoilCalculationService saveService = mock(SaveSoilCalculationService.class, invocation -> {
            Object[] args = invocation.getArguments();
            CalculationOrigin origin = (CalculationOrigin) args[2];
            calls.add(map("method", METHODS.get(invocation.getMethod().getName()), "fieldId", args[0],
                    "layerId", origin.soilAnalysisLayerId(), "automatic", origin.generatedAutomatically(),
                    "request", describe(args[1])));
            return SoilCalculation.builder().id(++sequence[0]).build();
        });
        GenerateSoilDiagnosisService service = new GenerateSoilDiagnosisService(soilAnalysisFacade, fieldFacade,
                farmFacade, saveService, deletePort, new CropDefaultsResolver(), new SoilFertilityIndicesCalculator());

        SoilDiagnosis diagnosis = service.generate(14L, USER);

        List<Map<String, Object>> generated = new ArrayList<>();
        for (SoilDiagnosis.Generated item : diagnosis.generated()) {
            generated.add(map("method", item.method().name(), "layer", item.layer()));
        }
        return map("status", "ok", "body",
                map("calculations", calls, "generated", generated, "pending", diagnosis.pending()));
    }

    private static Map<String, Object> layer(Gen gen, long id, Integer from, Integer to, boolean complete) {
        Map<String, Object> l = map("id", id, "rowIndex", (int) id - 1, "depthFromCm", from, "depthToCm", to,
                "consistencyStatus", gen.pick("OK", "OK", "OK", "NOT_POSSIBLE", "DIVERGENT", "OUT_OF_RANGE"));
        if (gen.chance(0.15)) {
            l.put("sampleLabel", "A" + id);
        }
        if (complete || gen.chance(0.9)) {
            l.put("calcium", gen.dec(0.2, 8, 2));
            l.put("magnesium", gen.dec(0.1, 3, 2));
            l.put("potassium", gen.dec(0.02, 0.6, 4));
            l.put("potentialAcidity", gen.dec(0.5, 10, 1));
        }
        if (gen.chance(0.6)) {
            l.put("aluminum", gen.dec(0, 2.5, 2));
        }
        if (gen.chance(0.2)) {
            l.put("sodium", gen.dec(0, 0.3, 2));
        }
        if (gen.chance(0.8)) {
            l.put("clayPercent", gen.dec(5, 80, 0));
        }
        if (gen.chance(0.7)) {
            l.put("smpIndex", gen.dec(4.2, 7.2, 1));
        }
        return l;
    }

    @Test
    void writeVectors() throws IOException {
        Gen gen = new Gen(SEED);
        String[] ufs = {"RS", "SC", "SP", "MG", "GO", "MT", "AM", null};
        String[] crops = {"Soja", "Milho", "Café", "Cana", "Mandioca", "Trigo", "Arroz irrigado", "quinoa", null,
                "Algodão", "Alfafa"};
        List<Map<String, Object>> cases = new ArrayList<>();
        for (int i = 0; i < 700; i++) {
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("1", map("area", gen.chance(0.8) ? gen.dec(1, 500, 2) : null, "crop", gen.pick(crops),
                    "uf", gen.pick(ufs)));
            fields.put("2", map("area", gen.dec(1, 300, 1), "crop", gen.pick(crops), "uf", gen.pick(ufs)));
            fields.put("3", map("area", gen.dec(1, 100, 0), "crop", gen.pick(crops), "uf", gen.pick(ufs)));
            List<Map<String, Object>> layers = new ArrayList<>();
            int shape = gen.random.nextInt(4);
            if (shape == 0) { // ponto único: 0-20 e 20-40
                layers.add(layer(gen, 11, 0, 20, true));
                layers.add(layer(gen, 12, 20, 40, true));
            } else if (shape == 1) { // 0-20, 20-40 e 40-60
                layers.add(layer(gen, 11, 0, 20, false));
                layers.add(layer(gen, 12, 20, 40, false));
                layers.add(layer(gen, 13, 40, 60, false));
            } else if (shape == 2) { // várias amostras sem profundidade, algumas ligadas a talhão
                for (int n = 0; n < 3; n++) {
                    Map<String, Object> l = layer(gen, 11 + n, null, null, true);
                    if (gen.chance(0.6)) {
                        l.put("fieldId", 1 + gen.random.nextInt(3));
                    }
                    layers.add(l);
                }
            } else { // uma linha só, com ou sem profundidade
                layers.add(layer(gen, 11, gen.chance(0.5) ? 0 : null, gen.chance(0.5) ? 20 : null, true));
            }
            cases.add(caseOf("diagnosis-random-" + i, map("report", map("fieldId", 1), "layers", layers,
                    "fields", fields)));
        }
        ParityVectors.write("diagnosis.json", Map.of("seed", SEED, "cases", cases));
        long withCalculations = cases.stream().filter(c -> !((List<?>) body(c).get("calculations")).isEmpty()).count();
        long withPending = cases.stream().filter(c -> !((List<?>) body(c).get("pending")).isEmpty()).count();
        assertThat(withCalculations).isGreaterThan(400);
        assertThat(withPending).isGreaterThan(300);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> body(Map<String, Object> entry) {
        return (Map<String, Object>) ((Map<String, Object>) entry.get("expected")).get("body");
    }

    private static Map<String, Object> caseOf(String name, Map<String, Object> input) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", name);
        entry.put("endpoint", "diagnosis");
        entry.put("request", input);
        entry.put("expected", run(input));
        return entry;
    }
}
