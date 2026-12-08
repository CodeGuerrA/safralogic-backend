package com.safralogic.backend.modules.agrocalculator.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilAmendmentCalculator;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationReader;
import com.safralogic.backend.modules.agrocalculator.application.service.FieldSoilContextResolver.Context;
import com.safralogic.backend.modules.agrocalculator.application.service.InterpretSoilLayerService.LayerAnalysis;
import com.safralogic.backend.modules.agrocalculator.application.service.SoilReportPicker.Depth;
import com.safralogic.backend.modules.agrocalculator.application.service.SoilReportPicker.Picked;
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
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceToken;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingMethodLabel;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.shared.util.NamedPhrase;

import lombok.RequiredArgsConstructor;

/**
 * Os cálculos do laudo de um talhão, só de leitura (nada é gravado no histórico). Parte do talhão do dono e das
 * fases da calculadora da tela (o laudo e a camada que a pessoa escolheu; na calagem, o método quando a região aceita
 * mais de um) e usa as mesmas regras do diagnóstico automático: calagem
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
    /** A mesma faixa em t/ha, pelo piso em sacas inteiras: 2 sacas de 60 kg são 0,12 t/ha. */
    private static final BigDecimal MIN_YIELD_BAGS_IN_TONS = MIN_YIELD_BAGS.multiply(BAG_KG).divide(KG_PER_TON, 2,
            RoundingMode.UNNECESSARY);
    private static final int MAX_YIELD_SCALE = 10;

    private final FieldSoilContextResolver contextResolver;
    private final SoilReportPicker reportPicker;
    private final InterpretSoilLayerService interpretService;
    private final RecommendFertilizationService fertilizationService;
    private final SoilAmendmentCalculator calculators;

    @Override
    @Transactional(readOnly = true)
    public FieldSoilInterpretation interpret(Long fieldId, SoilSelection selection, String userId) {
        Field field = contextResolver.ownedField(fieldId, userId);
        Picked picked = reportPicker.pick(field, userId, Depth.ANY, selection);
        LayerAnalysis analysis = interpretService.analyze(picked.report().getId(), picked.layer().getId(), userId);
        SoilInterpretation interpretation = analysis.interpretation();
        List<FieldSoilInterpretation.AttributeClass> attributes = interpretation.attributes().stream()
                .map(a -> new FieldSoilInterpretation.AttributeClass(a.attribute().getLabel(), a.value(),
                        a.unit() == null ? "" : a.unit().getSymbol(),
                        a.status() == InterpretationStatus.AVAILABLE ? a.className() : null,
                        a.status() == InterpretationStatus.AVAILABLE ? null : a.reason()))
                .toList();
        return new FieldSoilInterpretation(
                new SoilCalculationSource(picked.report().getFileName(), picked.readAt(), picked.layerName(), field.getCurrentCrop(),
                        analysis.region()),
                interpretation.manual(), attributes);
    }

    @Override
    @Transactional(readOnly = true)
    public FieldFertilization recommendFertilization(Long fieldId, BigDecimal expectedYieldBagsPerHectare,
            SoilSelection selection, String userId) {
        return recommend(contextResolver.ownedField(fieldId, userId), expectedYieldBagsPerHectare, selection, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public FieldFertilization recommendFertilizationInTons(Long fieldId, BigDecimal expectedYieldTonsPerHectare,
            SoilSelection selection, String userId) {
        Field field = contextResolver.ownedField(fieldId, userId);
        if (expectedYieldTonsPerHectare == null || expectedYieldTonsPerHectare.signum() <= 0) {
            throw missingYield(field);
        }
        // Faixa conferida no valor cru em t/ha, antes de qualquer conta: escala extrema não vira aritmética nem texto.
        if (Math.abs(expectedYieldTonsPerHectare.scale()) > MAX_YIELD_SCALE
                || expectedYieldTonsPerHectare.compareTo(MIN_YIELD_BAGS_IN_TONS) < 0
                || expectedYieldTonsPerHectare.compareTo(MAX_YIELD_TONS) > 0) {
            throw new SoilCalculationUnavailableException("A produtividade esperada informada está fora do que a "
                    + "calculadora aceita. Informe um valor entre " + ptBr(MIN_YIELD_BAGS_IN_TONS) + " e "
                    + ptBr(MAX_YIELD_TONS) + " toneladas por hectare.");
        }
        BigDecimal bags = expectedYieldTonsPerHectare.multiply(KG_PER_TON).divide(BAG_KG, 4, RoundingMode.HALF_UP);
        return recommend(field, bags, selection, userId);
    }

    private SoilCalculationUnavailableException missingYield(Field field) {
        return new SoilCalculationUnavailableException("Informe a produtividade esperada " + NamedPhrase.of("do talhão", field.getIdentification())
                + " (em sacas por hectare) para calcular a adubação.");
    }

    private FieldFertilization recommend(Field field, BigDecimal expectedYieldBagsPerHectare, SoilSelection selection,
            String userId) {
        if (expectedYieldBagsPerHectare == null || expectedYieldBagsPerHectare.signum() <= 0) {
            throw missingYield(field);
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
        FieldSoilContextResolver.requireCrop(field);
        Picked picked = reportPicker.pick(field, userId, Depth.ANY, selection);
        FertilizationRecommendation recommendation = fertilizationService.recommend(picked.report().getId(),
                picked.layer().getId(),
                new RecommendFertilizationService.Input(expectedYield, null, null, List.of()), userId);
        List<FieldFertilization.Dose> doses = recommendation.doses().stream()
                .map(d -> new FieldFertilization.Dose(d.nutrient().getLabel(), d.stage(), d.minimum(), d.maximum(),
                        d.note(), d.reason()))
                .toList();
        return new FieldFertilization(
                new SoilCalculationSource(picked.report().getFileName(), picked.readAt(), picked.layerName(), field.getCurrentCrop(),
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
    public FieldLiming calculateLiming(Long fieldId, AgronomicMethod requested, SoilSelection selection,
            String userId) {
        Context context = contextResolver.context(fieldId, userId);
        Field field = context.field();
        SoilRegion region = context.region();
        // Método pedido que a região não aceita é recusado antes de a pessoa escolher o laudo.
        if (requested != null) {
            requireAccepted(region, requested, field);
        }
        // Laudo e camada antes do método, na ordem da calculadora da tela.
        Picked picked = reportPicker.pick(field, userId, Depth.SURFACE, selection);
        AgronomicMethod method = requested == null ? regionMethod(region, field, selection.method()) : requested;
        requireAccepted(region, method, field);
        SoilSample sample = sample(picked, field);
        CropDefaults.LimingTarget target = context.defaults().liming();
        SoilCalculationSource source = new SoilCalculationSource(picked.report().getFileName(), picked.readAt(), picked.layerName(),
                field.getCurrentCrop(), region);
        LimeApplication standard = LimeApplication.standard();
        return switch (method) {
            case LIMING_BASE_SATURATION -> {
                if (target == null || target.targetBaseSaturation() == null) {
                    throw context.noTarget();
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
                    throw context.noTarget();
                }
                if (picked.layer().getSmpIndex() == null) {
                    throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo " + NamedPhrase.of("do talhão", field.getIdentification())
                            + " não tem o índice SMP lido, e no RS e em SC a dose sai "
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
                    throw context.noTarget();
                }
                if (picked.layer().getAluminum() == null || picked.layer().getClayPercent() == null) {
                    throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo " + NamedPhrase.of("do talhão", field.getIdentification())
                            + " precisa de alumínio e argila lidos para este método. "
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
    public FieldGypsum calculateGypsum(Long fieldId, SoilSelection selection, String userId) {
        Context context = contextResolver.context(fieldId, userId);
        Field field = context.field();
        AgronomicMethod method = context.region().getGypsumMethod();
        if (method == null) {
            throw new SoilCalculationUnavailableException("A região da fazenda " + NamedPhrase.of("do talhão", field.getIdentification())
                    + " não tem método de gesso calibrado na calculadora.");
        }
        Picked picked = reportPicker.pick(field, userId, Depth.SUBSURFACE, selection);
        SoilSample sample = sample(picked, field);
        SoilAnalysisLayer layer = picked.layer();
        if (layer.getClayPercent() == null) {
            throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo " + NamedPhrase.of("do talhão", field.getIdentification())
                    + " não tem argila lida, e a dose de gesso depende dela. "
                    + "Complete o laudo na revisão da análise de solo.");
        }
        CropDefaults.GypsumCrop crop = context.defaults().gypsum();
        if (crop == null) {
            throw context.noTarget();
        }
        // O corte do gesso compara o m% pleno: 20,04 passa de 20; o arredondado (20,0) não passaria.
        BigDecimal aluminumSaturation = sample.aluminumSaturation();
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
            inputs.add(new LabeledAmount("Saturação por alumínio (m%)", AgronomicRounding.round(aluminumSaturation, 1), "%"));
        }
        inputs.add(new LabeledAmount("Cálcio", layer.getCalcium(), "cmolc/dm³"));
        return new FieldGypsum(
                new SoilCalculationSource(picked.report().getFileName(), picked.readAt(), picked.layerName(), field.getCurrentCrop(),
                        context.region()),
                method, result.recommendation(), result.recommendationReason(), result.dosePerHectareKg(),
                result.totalKg(), field.getArea(), inputs);
    }

    private static void requireAccepted(SoilRegion region, AgronomicMethod method, Field field) {
        if (!region.getAcceptedLimingMethods().contains(method)) {
            String indicated = region.getAcceptedLimingMethods().stream().map(AgronomicMethod::getMethodName)
                    .collect(Collectors.joining(" ou "));
            throw new SoilCalculationUnavailableException("Para a região da fazenda " + NamedPhrase.of("do talhão", field.getIdentification())
                    + " o manual indica " + indicated + ", e não o método pedido.");
        }
    }

    /**
     * O método da região quando ela aceita um só. Com mais de um (MG), a pessoa escolhe, como nas teclas da tela, com
     * o padrão da região primeiro e marcado; o número que ela digitou é a posição que a tela desenhou ao lado da
     * opção.
     */
    private static AgronomicMethod regionMethod(SoilRegion region, Field field, String typedNumber) {
        if (region.getAcceptedLimingMethods().size() <= 1) {
            return region.getLimingMethod();
        }
        List<AgronomicMethod> methods = new ArrayList<>();
        methods.add(region.getLimingMethod());
        region.getAcceptedLimingMethods().stream().filter(m -> m != region.getLimingMethod()).sorted()
                .forEach(methods::add);
        OptionalInt typed = SoilChoiceToken.parseNumber(typedNumber);
        if (typed.isPresent() && typed.getAsInt() >= 1 && typed.getAsInt() <= methods.size()) {
            return methods.get(typed.getAsInt() - 1);
        }
        List<SoilChoiceOption> options = new ArrayList<>();
        for (int i = 0; i < methods.size(); i++) {
            options.add(new SoilChoiceOption(LimingMethodLabel.of(methods.get(i)),
                    i == 0 ? "Padrão da região" : null));
        }
        throw new SoilChoiceRequiredException(SoilChoicePhase.METHOD,
                "Qual método de calagem para " + NamedPhrase.of("o talhão", field.getIdentification()) + "?", options);
    }

    /** Ca, Mg, K e H+Al lidos, em cmolc/dm³; sem eles a camada não serve de base para a conta. */
    private static SoilSample sample(Picked picked, Field field) {
        return SoilAnalysisEnumMapping.cmolcSample(picked.layer()).orElseThrow(
                () -> new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo " + NamedPhrase.of("do talhão", field.getIdentification())
                        + " não tem Ca, Mg, K e H+Al lidos. Complete o laudo na "
                        + "revisão da análise de solo."));
    }
}
