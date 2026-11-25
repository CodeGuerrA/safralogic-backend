package com.safralogic.backend.modules.agrocalculator.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.facade.AgroCalculatorModuleFacade;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationReader;
import com.safralogic.backend.modules.agrocalculator.application.service.InterpretSoilLayerService.LayerAnalysis;
import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldGypsum;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldSoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LabeledAmount;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationSource;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

import lombok.RequiredArgsConstructor;

/**
 * Os cálculos do laudo de um talhão, só de leitura (nada é gravado no histórico). Parte do talhão do dono, escolhe
 * o laudo lido mais recente que tem camada do talhão e usa as mesmas regras do diagnóstico automático: calagem
 * na camada de 0 a 20 cm, gesso na de 20 a 40 cm, PRNT 100% (o do calcário comprado nunca é presumido) e alvo
 * pela cultura e região. O que falta vira {@link SoilCalculationUnavailableException} com o que fazer na tela.
 */
@Service
@RequiredArgsConstructor
public class FieldSoilCalculationService implements SoilCalculationReader {

    /** A NC do manual é para PRNT 100%; o PRNT do calcário comprado nunca é presumido. */
    private static final BigDecimal MANUAL_PRNT = new BigDecimal("100");
    /** A saca de soja e de milho tem 60 kg; o domínio da adubação trabalha em t/ha, de 0,1 a 30 (a faixa da API). */
    private static final BigDecimal BAG_KG = new BigDecimal("60");
    private static final BigDecimal KG_PER_TON = new BigDecimal("1000");
    private static final BigDecimal MIN_YIELD_TONS = new BigDecimal("0.1");
    private static final BigDecimal MAX_YIELD_TONS = new BigDecimal("30");
    /** A mesma faixa em sacas inteiras (2 a 500), derivada das constantes em t/ha: arredonda para dentro. */
    private static final BigDecimal MIN_YIELD_BAGS = MIN_YIELD_TONS.multiply(KG_PER_TON).divide(BAG_KG, 0,
            RoundingMode.CEILING);
    private static final BigDecimal MAX_YIELD_BAGS = MAX_YIELD_TONS.multiply(KG_PER_TON).divide(BAG_KG, 0,
            RoundingMode.FLOOR);
    private static final int MAX_YIELD_SCALE = 10;

    private final SoilAnalysisModuleFacade soilAnalysis;
    private final OwnedFieldFinder fieldFinder;
    private final FarmModuleFacade farmFacade;
    private final InterpretSoilLayerService interpretService;
    private final RecommendFertilizationService fertilizationService;
    private final AgroCalculatorModuleFacade calculators;

    /** A camada de que a conta parte. */
    private enum Depth {
        /** A de 0 a 20 cm; sem ela, a primeira do talhão. */
        ANY,
        /** A de 0 a 20 cm, que a calagem usa. */
        SURFACE,
        /** A de 20 a 40 cm, que o gesso usa. */
        SUBSURFACE
    }

    private record Picked(SoilAnalysis report, SoilAnalysisLayer layer) {
        String layerName() {
            return SoilReportOrigin.describeLayer(layer.getDepthFromCm(), layer.getDepthToCm(),
                    layer.getSampleLabel(), layer.getRowIndex());
        }
    }

    private record Context(Field field, SoilRegion region, CropDefaults defaults) {
    }

    @Override
    @Transactional(readOnly = true)
    public FieldSoilInterpretation interpret(Long fieldId, String userId) {
        Field field = fieldFinder.findFieldById(fieldId, userId);
        Picked picked = pick(field, userId, Depth.ANY);
        LayerAnalysis analysis = interpretService.analyze(picked.report().getId(), picked.layer().getId(), userId);
        SoilInterpretation interpretation = analysis.interpretation();
        List<FieldSoilInterpretation.AttributeClass> attributes = interpretation.attributes().stream()
                .map(a -> new FieldSoilInterpretation.AttributeClass(a.attribute().getLabel(), a.value(),
                        a.unit() == null ? "" : a.unit().getSymbol(),
                        a.status() == InterpretationStatus.AVAILABLE ? a.className() : null,
                        a.status() == InterpretationStatus.AVAILABLE ? null : a.reason()))
                .toList();
        return new FieldSoilInterpretation(
                new SoilCalculationSource(picked.report().getFileName(), picked.layerName(), field.getCurrentCrop(),
                        analysis.region()),
                interpretation.manual(), attributes);
    }

    @Override
    @Transactional(readOnly = true)
    public FieldFertilization recommendFertilization(Long fieldId, BigDecimal expectedYieldBagsPerHectare,
            String userId) {
        Field field = fieldFinder.findFieldById(fieldId, userId);
        if (expectedYieldBagsPerHectare == null || expectedYieldBagsPerHectare.signum() <= 0) {
            throw new SoilCalculationUnavailableException("Informe a produtividade esperada do talhão "
                    + field.getIdentification() + " (em sacas por hectare) para calcular a adubação.");
        }
        // Faixa conferida no valor cru, antes de qualquer conta: escala extrema (1E+1000) não vira aritmética nem texto.
        if (Math.abs(expectedYieldBagsPerHectare.scale()) > MAX_YIELD_SCALE
                || expectedYieldBagsPerHectare.compareTo(MIN_YIELD_BAGS) < 0
                || expectedYieldBagsPerHectare.compareTo(MAX_YIELD_BAGS) > 0) {
            throw new SoilCalculationUnavailableException("A produtividade esperada informada está fora do que a "
                    + "calculadora aceita. Informe um valor entre " + MIN_YIELD_BAGS + " e " + MAX_YIELD_BAGS
                    + " sacas por hectare.");
        }
        // O domínio trabalha em t/ha; a saca é de 60 kg (soja e milho), e a conversão é feita aqui, nunca pelo modelo.
        BigDecimal expectedYield = expectedYieldBagsPerHectare.multiply(BAG_KG).divide(KG_PER_TON, 4,
                RoundingMode.HALF_UP);
        requireCrop(field);
        Picked picked = pick(field, userId, Depth.ANY);
        FertilizationRecommendation recommendation = fertilizationService.recommend(picked.report().getId(),
                picked.layer().getId(),
                new RecommendFertilizationService.Input(expectedYield, null, null, List.of()), userId);
        List<FieldFertilization.Dose> doses = recommendation.doses().stream()
                .map(d -> new FieldFertilization.Dose(d.nutrient().getLabel(), d.stage(), d.minimum(), d.maximum(),
                        d.note(), d.reason()))
                .toList();
        return new FieldFertilization(
                new SoilCalculationSource(picked.report().getFileName(), picked.layerName(), field.getCurrentCrop(),
                        recommendation.region()),
                recommendation.manual(),
                recommendation.crop() == null ? field.getCurrentCrop() : recommendation.crop().getLabel(), doses,
                withYieldPremise(expectedYieldBagsPerHectare, expectedYield, recommendation.assumptions()));
    }

    /** Instância nova a cada uso: DecimalFormat não é thread-safe. */
    private static String ptBr(BigDecimal value) {
        return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.of("pt", "BR"))).format(value);
    }

    private static List<String> withYieldPremise(BigDecimal bags, BigDecimal tons, List<String> assumptions) {
        List<String> all = new ArrayList<>();
        all.add(ptBr(bags) + " sc/ha, " + ptBr(tons) + " t/ha com saca de 60 kg.");
        all.addAll(assumptions);
        return all;
    }

    @Override
    @Transactional(readOnly = true)
    public FieldLiming calculateLiming(Long fieldId, AgronomicMethod requested, String userId) {
        Context context = context(fieldId, userId);
        Field field = context.field();
        SoilRegion region = context.region();
        AgronomicMethod method = requested == null ? region.getLimingMethod() : requested;
        if (!region.getAcceptedLimingMethods().contains(method)) {
            String indicated = region.getAcceptedLimingMethods().stream().map(AgronomicMethod::getMethodName)
                    .collect(Collectors.joining(" ou "));
            throw new SoilCalculationUnavailableException("Para a região da fazenda do talhão "
                    + field.getIdentification() + " o manual indica " + indicated + ", e não o método pedido.");
        }
        Picked picked = pick(field, userId, Depth.SURFACE);
        SoilSample sample = sample(picked, field);
        CropDefaults.LimingTarget target = context.defaults().liming();
        SoilCalculationSource source = new SoilCalculationSource(picked.report().getFileName(), picked.layerName(),
                field.getCurrentCrop(), region);
        LimeApplication standard = LimeApplication.standard();
        return switch (method) {
            case LIMING_BASE_SATURATION -> {
                if (target == null || target.targetBaseSaturation() == null) {
                    throw noTarget(context);
                }
                LimingRequirement result = calculators.calculateLimingRequirement(new LimingRequirementDomainRequest(
                        sample, BigDecimal.valueOf(target.targetBaseSaturation()), MANUAL_PRNT, field.getArea(),
                        standard));
                yield new FieldLiming(source, method, result.dosePerHectareTons(), result.totalTons(),
                        field.getArea(),
                        List.of(new LabeledAmount("Saturação por bases atual (V%)", result.currentBaseSaturation(),
                                "%"),
                                new LabeledAmount("Saturação por bases desejada (V%)", result.targetBaseSaturation(),
                                        "%"),
                                new LabeledAmount("CTC a pH 7", result.totalCec(), "cmolc/dm³")),
                        target.note() == null ? List.of() : List.of(target.note()));
            }
            case LIMING_SMP_INDEX -> {
                if (target == null || target.targetPh() == null) {
                    throw noTarget(context);
                }
                if (picked.layer().getSmpIndex() == null) {
                    throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo do talhão "
                            + field.getIdentification() + " não tem o índice SMP lido, e no RS e em SC a dose sai "
                            + "da tabela do SMP. Complete o laudo na revisão da análise de solo.");
                }
                SmpLiming result = calculators.calculateSmpLiming(new SmpLimingDomainRequest(
                        picked.layer().getSmpIndex(), target.targetPh(), MANUAL_PRNT, field.getArea(), standard));
                List<String> warnings = new ArrayList<>();
                if (result.lowBufferWarning() != null) {
                    warnings.add(result.lowBufferWarning());
                }
                yield new FieldLiming(source, method, result.dosePerHectareTons(), result.totalTons(),
                        field.getArea(),
                        List.of(new LabeledAmount("Índice SMP", result.smpIndex(), ""),
                                new LabeledAmount("Dose tabelada (PRNT 100%)", result.tabulatedDoseTons(), "t/ha")),
                        warnings);
            }
            case LIMING_ALUMINUM_CALCIUM_MAGNESIUM -> {
                if (target == null || target.limingCrop() == null) {
                    throw noTarget(context);
                }
                if (picked.layer().getAluminum() == null || picked.layer().getClayPercent() == null) {
                    throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo do talhão "
                            + field.getIdentification() + " precisa de alumínio e argila lidos para este método. "
                            + "Complete o laudo na revisão da análise de solo.");
                }
                AluminumCalciumMagnesiumLiming result = calculators.calculateAluminumCalciumMagnesiumLiming(
                        new AluminumCalciumMagnesiumLimingDomainRequest(sample, picked.layer().getClayPercent(),
                                null, null, null, MANUAL_PRNT, field.getArea(), standard, target.limingCrop()));
                yield new FieldLiming(source, method, result.dosePerHectareTons(), result.totalTons(),
                        field.getArea(),
                        List.of(new LabeledAmount("Capacidade-tampão (Y)", result.bufferCapacity(), ""),
                                new LabeledAmount("CTC efetiva", result.effectiveCec(), "cmolc/dm³"),
                                new LabeledAmount("Correção da acidez (CA)", result.acidityCorrectionTons(), "t/ha"),
                                new LabeledAmount("Correção de Ca e Mg (CD)", result.deficiencyCorrectionTons(),
                                        "t/ha")),
                        result.cropWarnings());
            }
            default -> throw new SoilCalculationUnavailableException(
                    "Esse método de calagem não é calculado pelo assistente.");
        };
    }

    @Override
    @Transactional(readOnly = true)
    public FieldGypsum calculateGypsum(Long fieldId, String userId) {
        Context context = context(fieldId, userId);
        Field field = context.field();
        AgronomicMethod method = context.region().getGypsumMethod();
        if (method == null) {
            throw new SoilCalculationUnavailableException("A região da fazenda do talhão "
                    + field.getIdentification() + " não tem método de gesso calibrado na calculadora.");
        }
        Picked picked = pick(field, userId, Depth.SUBSURFACE);
        SoilSample sample = sample(picked, field);
        SoilAnalysisLayer layer = picked.layer();
        if (layer.getClayPercent() == null) {
            throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo do talhão "
                    + field.getIdentification() + " não tem argila lida, e a dose de gesso depende dela. "
                    + "Complete o laudo na revisão da análise de solo.");
        }
        CropDefaults.GypsumCrop crop = context.defaults().gypsum();
        if (crop == null) {
            throw noTarget(context);
        }
        BigDecimal aluminumSaturation = calculators.calculateFertilityIndices(sample).aluminumSaturation();
        GypsumRequirement result;
        if (method == AgronomicMethod.GYPSUM_BOLETIM_100) {
            result = calculators.calculateBoletim100Gypsum(new Boletim100GypsumDomainRequest(layer.getClayPercent(),
                    ClayUnit.PERCENT, crop.boletim100Crop(), aluminumSaturation, layer.getCalcium(),
                    CationUnit.CMOLC_DM3, field.getArea()));
        } else {
            if (crop.cropCycleType() == null) {
                throw new SoilCalculationUnavailableException(crop.cycleReason());
            }
            result = calculators.calculateGypsumRequirement(new GypsumRequirementDomainRequest(
                    layer.getClayPercent(), ClayUnit.PERCENT, crop.cropCycleType(), aluminumSaturation,
                    layer.getCalcium(), CationUnit.CMOLC_DM3, field.getArea()));
        }
        List<LabeledAmount> inputs = new ArrayList<>();
        inputs.add(new LabeledAmount("Argila", layer.getClayPercent(), "%"));
        if (aluminumSaturation != null) {
            inputs.add(new LabeledAmount("Saturação por alumínio (m%)", aluminumSaturation, "%"));
        }
        inputs.add(new LabeledAmount("Cálcio", layer.getCalcium(), "cmolc/dm³"));
        return new FieldGypsum(
                new SoilCalculationSource(picked.report().getFileName(), picked.layerName(), field.getCurrentCrop(),
                        context.region()),
                method, result.recommendation(), result.recommendationReason(), result.dosePerHectareKg(),
                result.totalKg(), field.getArea(), inputs, List.of());
    }

    /** O talhão do dono com a região da fazenda e o que a cultura dá de alvo; exige cultura e UF. */
    private Context context(Long fieldId, String userId) {
        Field field = fieldFinder.findFieldById(fieldId, userId);
        requireCrop(field);
        Farm farm = farmFacade.findFarmById(field.getFarmId(), userId);
        SoilRegion region = SoilRegion.ofUf(farm.getState());
        if (region == SoilRegion.UNDEFINED) {
            throw new SoilCalculationUnavailableException("A fazenda do talhão " + field.getIdentification()
                    + " não tem o estado (UF) informado, e o método de cálculo depende da região. "
                    + "Informe o estado na ficha da fazenda.");
        }
        return new Context(field, region, calculators.resolveCropDefaults(region, field.getCurrentCrop()));
    }

    private static void requireCrop(Field field) {
        if (field.getCurrentCrop() == null || field.getCurrentCrop().isBlank()) {
            throw new SoilCalculationUnavailableException("O talhão " + field.getIdentification()
                    + " não tem cultura informada. Informe a cultura na ficha do talhão.");
        }
    }

    private static SoilCalculationUnavailableException noTarget(Context context) {
        String reason = context.defaults().limingReason();
        return new SoilCalculationUnavailableException("Para o talhão " + context.field().getIdentification() + ": "
                + (reason != null ? reason : "a cultura do talhão não dá alvo para esta região.")
                + " Confira a cultura na ficha do talhão.");
    }

    /** Ca, Mg, K e H+Al lidos, em cmolc/dm³; sem eles a camada não serve de base para a conta. */
    private static SoilSample sample(Picked picked, Field field) {
        return SoilAnalysisEnumMapping.cmolcSample(picked.layer()).orElseThrow(
                () -> new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo do talhão "
                        + field.getIdentification() + " não tem Ca, Mg, K e H+Al lidos. Complete o laudo na "
                        + "revisão da análise de solo."));
    }

    /**
     * O laudo lido mais recente que tem camada do talhão na profundidade pedida. O talhão vem sempre do dono (a
     * facade do laudo confere); id de laudo ou de camada nunca vem de fora.
     */
    private Picked pick(Field field, String userId, Depth depth) {
        String name = field.getIdentification();
        List<SoilAnalysis> reports = soilAnalysis.listByField(field.getId(), Pageable.unpaged(), userId).getContent()
                .stream()
                .filter(r -> r.getExtractionStatus() == ExtractionStatus.EXTRACTED
                        || r.getExtractionStatus() == ExtractionStatus.REVIEWED)
                .sorted(Comparator.comparing(SoilAnalysis::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        if (reports.isEmpty()) {
            throw new SoilCalculationUnavailableException("O talhão " + name + " ainda não tem laudo de solo lido. "
                    + "Envie o laudo na aba Análises de solo do talhão.");
        }
        boolean anyLinked = false;
        for (SoilAnalysis report : reports) {
            List<SoilAnalysisLayer> layers = soilAnalysis.listLayers(report.getId(), userId);
            boolean multiSample = SampleField.isMultiSample(layers);
            List<SoilAnalysisLayer> ofField = layers.stream()
                    .filter(l -> field.getId().equals(SampleField.of(report, l, multiSample))).toList();
            anyLinked |= !ofField.isEmpty();
            Optional<SoilAnalysisLayer> chosen = switch (depth) {
                case ANY -> ofField.stream().filter(l -> l.isDepth(0, 20)).findFirst()
                        .or(() -> ofField.stream().findFirst());
                case SURFACE -> ofField.stream().filter(l -> l.isDepth(0, 20)).findFirst();
                case SUBSURFACE -> ofField.stream().filter(l -> l.isDepth(20, 40)).findFirst();
            };
            if (chosen.isPresent()) {
                Picked picked = new Picked(report, chosen.get());
                requireConsistent(picked, name);
                return picked;
            }
        }
        if (!anyLinked) {
            throw new SoilCalculationUnavailableException("O laudo do talhão " + name + " tem amostras que ainda "
                    + "não foram ligadas a um talhão. Ligue a amostra na revisão da análise de solo.");
        }
        throw new SoilCalculationUnavailableException("O laudo do talhão " + name + " não tem a camada de "
                + (depth == Depth.SUBSURFACE ? "20 a 40 cm que o gesso usa" : "0 a 20 cm que a calagem usa")
                + ". Informe a profundidade da amostra na revisão da análise de solo.");
    }

    private static void requireConsistent(Picked picked, String fieldName) {
        ConsistencyStatus status = picked.layer().getConsistencyStatus();
        if (status != null && status != ConsistencyStatus.OK && status != ConsistencyStatus.NOT_POSSIBLE) {
            throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo do talhão "
                    + fieldName + " tem teores que não batem com o laudo ou fora do plausível. Revise a camada "
                    + "na revisão da análise de solo antes de calcular.");
        }
    }
}
