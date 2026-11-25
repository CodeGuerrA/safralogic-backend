package com.safralogic.backend.modules.agrocalculator.parity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;


import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.util.RawValue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import com.safralogic.backend.modules.agrocalculator.api.dto.request.AluminumCalciumMagnesiumLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.Boletim100GypsumRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.GypsumRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.LimingRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SmpLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SoilSampleRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.AluminumCalciumMagnesiumLimingResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.Boletim100GypsumCropResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.CationBalanceResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.CropDefaultsResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.FertilizationResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.LimingCropResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilInterpretationResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilRegionResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.GypsumRequirementResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.LimingRequirementResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SmpLimingResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilFertilityIndicesResponse;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropHistoryEntry;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.PrintedContent;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilExtendedContents;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.FertilizationRecommender;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.OrganicMatterConversion;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilInterpretationService;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;

/**
 * Executa um pedido pelo MESMO caminho do controller (desserializa o corpo,
 * valida com o Bean Validation, converte para o domínio, calcula e monta o DTO
 * de resposta) e devolve o que o app deve reproduzir:
 * <ul>
 *   <li>{@code ok}: {@code body} é a resposta JSON completa, serializada pelo
 *       Jackson do Spring (campos {@code BigDecimal} com a escala do Java);</li>
 *   <li>{@code business}: erro de regra do domínio (código e mensagem);</li>
 *   <li>{@code invalid}: violações do Bean Validation (mensagens ordenadas).</li>
 * </ul>
 */
final class CalculatorHarness {

    static final ObjectMapper MAPPER = JsonMapper.builder().configureForJackson2()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private final SoilFertilityIndicesCalculator indices = new SoilFertilityIndicesCalculator();
    private final CationBalanceCalculator balance = new CationBalanceCalculator();
    private final LimingRequirementCalculator liming = new LimingRequirementCalculator();
    private final SmpLimingCalculator smp = new SmpLimingCalculator();
    private final GypsumRequirementCalculator gypsum = new GypsumRequirementCalculator();
    private final Boletim100GypsumCalculator boletim100 = new Boletim100GypsumCalculator();
    private final SoilInterpretationService interpretation = new SoilInterpretationService(indices);
    private final FertilizationRecommender fertilizer = new FertilizationRecommender();
    private final CropDefaultsResolver cropDefaults = new CropDefaultsResolver();
    private final AluminumCalciumMagnesiumLimingCalculator aluminumCalciumMagnesium =
            new AluminumCalciumMagnesiumLimingCalculator();

    /**
     * Entrada da interpretação de uma camada: o que o InterpretSoilLayerService monta a partir do
     * laudo gravado (aqui vem direto do vetor, com os números como texto).
     */
    @SuppressWarnings("unchecked")
    private static SoilInterpretationRequest interpretationRequest(Map<String, Object> in) {
        Map<String, Object> ext = (Map<String, Object>) in.getOrDefault("extended", Map.of());
        SoilExtendedContents extended = new SoilExtendedContents(dec(ext.get("clayPercent")), dec(ext.get("phosphorus")),
                enumOf(ReportedExtractor.class, ext.get("phosphorusMethod")),
                enumOf(ReportedExtractor.class, ext.get("potassiumMethod")), dec(ext.get("organicMatter")),
                enumOf(InterpretationUnit.class, ext.get("organicMatterUnit")), dec(ext.get("sulfur")),
                dec(ext.get("subsoilSulfur")), dec(ext.get("boron")), dec(ext.get("copper")), dec(ext.get("iron")),
                dec(ext.get("manganese")), dec(ext.get("zinc")));
        Map<InterpretedAttribute, PrintedContent> printed = new java.util.EnumMap<>(InterpretedAttribute.class);
        Map<String, Object> printedIn = (Map<String, Object>) in.getOrDefault("printed", Map.of());
        printedIn.forEach((attribute, item) -> {
            Map<String, Object> content = (Map<String, Object>) item;
            printed.put(InterpretedAttribute.valueOf(attribute), new PrintedContent(dec(content.get("value")),
                    InterpretationUnit.valueOf((String) content.get("unit"))));
        });
        return new SoilInterpretationRequest(SoilRegion.ofUf((String) in.get("uf")),
                in.get("depthFromCm") == null ? null : ((Number) in.get("depthFromCm")).intValue(),
                (String) in.get("crop"), dec(in.get("calcium")), dec(in.get("magnesium")), dec(in.get("potassium")),
                dec(in.get("sodium")), dec(in.get("aluminum")), dec(in.get("potentialAcidity")), printed, extended);
    }

    /**
     * A montagem do RecommendFertilizationService.recommend (aplicação), sem o banco: as classes da
     * interpretação, a cultura do talhão, a argila, a CTC e a MO da camada, e o que o agrônomo informa.
     */
    @SuppressWarnings("unchecked")
    private FertilizationRecommendation recommendFertilization(Map<String, Object> in) {
        SoilInterpretationRequest layer = interpretationRequest(in);
        SoilInterpretation interpreted = interpretation.interpret(layer);
        Map<String, Object> input = (Map<String, Object>) in.getOrDefault("fertilization", Map.of());
        List<CropHistoryEntry> history = new ArrayList<>();
        for (Object item : (List<Object>) input.getOrDefault("cropHistory", List.of())) {
            Map<String, Object> entry = (Map<String, Object>) item;
            history.add(new CropHistoryEntry(PreviousCrop.valueOf((String) entry.get("type")),
                    dec(entry.get("sacksPerHectare")), ((Number) entry.get("yearsAgo")).intValue()));
        }
        List<String> assumptions = new ArrayList<>();
        FieldCrop crop = FieldCrop.match(layer.crop()).orElse(null);
        SoilExtendedContents ext = layer.extended();
        java.math.BigDecimal organicMatterPercent = crop != FieldCrop.CORN || ext.organicMatter() == null
                || ext.organicMatterUnit() == null ? null
                : OrganicMatterConversion.convert(ext.organicMatter(), ext.organicMatterUnit(),
                        InterpretationUnit.PERCENT, assumptions);
        java.math.BigDecimal totalCec = layer.calcium() == null || layer.magnesium() == null
                || layer.potassium() == null || layer.potentialAcidity() == null ? null
                : new SoilSample(layer.calcium(), layer.magnesium(), layer.potassium(), layer.sodium(),
                        layer.aluminum(), layer.potentialAcidity(), CationUnit.CMOLC_DM3).totalCec();
        FertilizationRecommendation recommendation = fertilizer.recommend(new FertilizationRequest(layer.region(), crop,
                dec(input.get("expectedYield")), interpreted, ext.clayPercent(), totalCec, organicMatterPercent,
                enumOf(CroppingOrder.class, input.get("croppingOrder")),
                enumOf(PreviousCrop.class, input.get("previousCrop")), history));
        if (assumptions.isEmpty()) {
            return recommendation;
        }
        List<String> all = new ArrayList<>(recommendation.assumptions());
        all.addAll(assumptions);
        return new FertilizationRecommendation(recommendation.region(), recommendation.manual(),
                recommendation.crop(), recommendation.doses(), all);
    }

    private static java.math.BigDecimal dec(Object value) {
        return value == null ? null : new java.math.BigDecimal(value.toString());
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, Object value) {
        return value == null ? null : Enum.valueOf(type, value.toString());
    }

    /** Um caso de vetor: endpoint, corpo do pedido e a saída do Java. */
    Map<String, Object> run(String name, String endpoint, Map<String, Object> request) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", name);
        entry.put("endpoint", endpoint);
        entry.put("request", request);
        entry.put("expected", expected(endpoint, request));
        return entry;
    }

    private Map<String, Object> expected(String endpoint, Map<String, Object> request) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            Object response = dispatch(endpoint, request, out);
            if (response != null) {
                out.put("status", "ok");
                // RawValue: o texto exato que o Jackson escreve no HTTP (valueToTree normalizaria 11.20 para 11.2).
                out.put("body", new RawValue(MAPPER.writeValueAsString(response)));
            }
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        } catch (AgroCalculationInputException e) {
            out.clear();
            out.put("status", "business");
            out.put("code", e.getErrorCode().name());
            out.put("message", e.getMessage());
        }
        return out;
    }

    private <T> T read(Map<String, Object> request, Class<T> type, Map<String, Object> out) {
        T dto = MAPPER.convertValue(request, type);
        List<String> all = new ArrayList<>();
        for (ConstraintViolation<T> violation : VALIDATOR.validate(dto)) {
            all.add(violation.getMessage());
        }
        all.sort(String::compareTo);
        if (!all.isEmpty()) {
            out.put("status", "invalid");
            out.put("violations", all);
            return null;
        }
        return dto;
    }

    private Object dispatch(String endpoint, Map<String, Object> request, Map<String, Object> out) {
        switch (endpoint) {
            case "soil-fertility-indices": {
                SoilSampleRequest dto = read(request, SoilSampleRequest.class, out);
                return dto == null ? null : SoilFertilityIndicesResponse.from(indices.calculate(dto.toDomain()));
            }
            case "cation-balance": {
                SoilSampleRequest dto = read(request, SoilSampleRequest.class, out);
                return dto == null ? null : CationBalanceResponse.from(balance.calculate(dto.toDomain()));
            }
            case "liming": {
                LimingRequirementRequest dto = read(request, LimingRequirementRequest.class, out);
                return dto == null ? null : LimingRequirementResponse.from(liming.calculate(dto.toDomain()),
                        SoilRegion.ofUf(dto.stateUf()));
            }
            case "liming-smp": {
                SmpLimingRequest dto = read(request, SmpLimingRequest.class, out);
                return dto == null ? null : SmpLimingResponse.from(smp.calculate(dto.toDomain()),
                        SoilRegion.ofUf(dto.stateUf()));
            }
            case "liming-aluminum-calcium-magnesium": {
                AluminumCalciumMagnesiumLimingRequest dto =
                        read(request, AluminumCalciumMagnesiumLimingRequest.class, out);
                return dto == null ? null : AluminumCalciumMagnesiumLimingResponse.from(
                        aluminumCalciumMagnesium.calculate(dto.toDomain()), SoilRegion.ofUf(dto.stateUf()));
            }
            case "gypsum": {
                GypsumRequirementRequest dto = read(request, GypsumRequirementRequest.class, out);
                return dto == null ? null : GypsumRequirementResponse.from(gypsum.calculate(dto.toDomain()),
                        SoilRegion.ofUf(dto.stateUf()));
            }
            case "gypsum-boletim-100": {
                Boletim100GypsumRequest dto = read(request, Boletim100GypsumRequest.class, out);
                return dto == null ? null : GypsumRequirementResponse.from(boletim100.calculate(dto.toDomain()),
                        SoilRegion.ofUf(dto.stateUf()));
            }
            case "interpretation":
                return SoilInterpretationResponse.from(interpretation.interpret(interpretationRequest(request)));
            case "fertilization":
                return FertilizationResponse.from(recommendFertilization(request));
            case "get:regions":
                return SoilRegionResponse.from(SoilRegion.ofUf((String) request.get("uf")));
            case "get:crop-defaults":
                return CropDefaultsResponse.from(cropDefaults.resolve(SoilRegion.ofUf((String) request.get("uf")),
                        (String) request.get("crop")));
            case "get:liming-crops":
                return Arrays.stream(LimingCrop.values()).map(LimingCropResponse::from).toList();
            case "get:gypsum-boletim-100-crops":
                return Arrays.stream(Boletim100GypsumCrop.values()).map(Boletim100GypsumCropResponse::from).toList();
            default:
                throw new IllegalArgumentException("endpoint desconhecido: " + endpoint);
        }
    }

    /** Gerador de entradas com semente fixa: números saem como TEXTO, preservando a escala digitada. */
    static final class Gen {
        final Random random;

        Gen(long seed) {
            this.random = new Random(seed);
        }

        /** Decimal uniforme em [min, max] com {@code scale} casas, como texto. */
        String dec(double min, double max, int scale) {
            double value = min + random.nextDouble() * (max - min);
            return java.math.BigDecimal.valueOf(value).setScale(scale, java.math.RoundingMode.HALF_UP).toPlainString();
        }

        String dec(double min, double max) {
            return dec(min, max, random.nextInt(4));
        }

        boolean chance(double probability) {
            return random.nextDouble() < probability;
        }

        <T> T pick(List<T> options) {
            return options.get(random.nextInt(options.size()));
        }

        @SafeVarargs
        final <T> T pick(T... options) {
            return options[random.nextInt(options.length)];
        }

        /** Modo de aplicação opcional (PF 5-40 cm, SC 1-100 %); às vezes só um dos dois. */
        void maybeApplication(Map<String, Object> request) {
            if (!chance(0.4)) {
                return;
            }
            Map<String, Object> application = new LinkedHashMap<>();
            if (chance(0.8)) {
                application.put("incorporationDepthCm", chance(0.5) ? String.valueOf(5 + random.nextInt(36)) : dec(5, 40, 1));
            }
            if (chance(0.8)) {
                application.put("coveredSurfacePercent", chance(0.5) ? String.valueOf(1 + random.nextInt(100)) : dec(1, 100, 1));
            }
            request.put("application", application);
        }

        /** Preço do corretivo opcional, com ou sem frete. */
        void maybePrice(Map<String, Object> request) {
            if (!chance(0.35)) {
                return;
            }
            Map<String, Object> price = new LinkedHashMap<>();
            price.put("pricePerTon", dec(20, 600, 2));
            if (chance(0.6)) {
                price.put("freightPerTon", dec(0, 120, 2));
            }
            request.put("price", price);
        }

        void maybeArea(Map<String, Object> request) {
            if (chance(0.5)) {
                request.put("areaHectares", chance(0.5) ? String.valueOf(1 + random.nextInt(500)) : dec(0.5, 800, 2));
            }
        }

        void maybeUf(Map<String, Object> request) {
            if (chance(0.7)) {
                request.put("stateUf", pick("RS", "SC", "SP", "MG", "GO", "MT", "DF", "BA", "PR", "xx", "sp", " mg "));
            }
        }

        /** Amostra de solo de um laudo plausível, nas duas unidades. */
        Map<String, Object> soilSample(boolean withAluminum) {
            boolean mmol = chance(0.4);
            double k = mmol ? 10 : 1;
            Map<String, Object> sample = new LinkedHashMap<>();
            sample.put("calcium", dec(0, 8 * k));
            sample.put("magnesium", dec(0, 4 * k));
            sample.put("potassium", dec(0, 0.8 * k, 2 + (mmol ? 0 : 1)));
            if (chance(0.3)) {
                sample.put("sodium", dec(0, 0.4 * k, 2));
            }
            if (withAluminum || chance(0.5)) {
                sample.put("aluminum", dec(0, 2 * k));
            }
            sample.put("potentialAcidity", dec(0, 14 * k));
            sample.put("unit", mmol ? "MMOLC_DM3" : "CMOLC_DM3");
            return sample;
        }
    }
}
