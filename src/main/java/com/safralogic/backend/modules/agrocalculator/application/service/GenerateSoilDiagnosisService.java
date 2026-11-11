package com.safralogic.backend.modules.agrocalculator.application.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilDiagnosis;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilDiagnosis.Generated;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Diagnóstico do talhão a partir do laudo lido (INT-02): índices e balanço de cada camada
 * conferida, calagem na 0-20 cm e gesso com a 20-40 cm, gravados no histórico como
 * automáticos. Roda sozinho depois da leitura e pelo botão "Gerar diagnóstico"; nos dois
 * casos em nome do dono, com as mesmas checagens de posse de qualquer requisição.
 *
 * Nada é inventado (decisões do Carlos, 30/09): a calagem é a NC do manual a PRNT 100% — o
 * agrônomo ajusta pelo calcário comprado —, o alvo e o ciclo vêm da cultura do talhão
 * (CALC-09), e o que falta vira pendência em texto.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GenerateSoilDiagnosisService {

    /** A NC do manual é para PRNT 100%; o PRNT do calcário comprado nunca é presumido. */
    private static final BigDecimal MANUAL_PRNT = new BigDecimal("100");

    private final SoilAnalysisModuleFacade soilAnalysisFacade;
    private final FieldModuleFacade fieldFacade;
    private final FarmModuleFacade farmFacade;
    private final SaveSoilCalculationService saveService;
    private final SoilCalculationDeletePort deletePort;
    private final CropDefaultsResolver cropDefaultsResolver;
    private final SoilFertilityIndicesCalculator indicesCalculator;

    /** O talhão do laudo com o que a cultura e a região dele dizem. */
    private record FieldContext(Long fieldId, BigDecimal area, String crop, SoilRegion region,
            CropDefaults defaults) {
    }

    @Transactional
    public SoilDiagnosis generate(Long soilAnalysisId, String userId) {
        SoilAnalysis report = soilAnalysisFacade.findById(soilAnalysisId, userId);
        List<SoilAnalysisLayer> layers = soilAnalysisFacade.listLayers(soilAnalysisId, userId);
        // Laudo de várias amostras sem profundidade: cada amostra pode ser de um talhão (EXT-09).
        boolean multiSample = SampleField.isMultiSample(layers);
        Map<Long, FieldContext> contexts = new HashMap<>();

        // Idempotente: os automáticos deste laudo são trocados; os salvos pelo agrônomo ficam.
        deletePort.deleteGeneratedAutomatically(soilAnalysisId);

        List<Generated> generated = new ArrayList<>();
        List<String> pending = new ArrayList<>();

        List<SoilAnalysisLayer> usable = new ArrayList<>();
        for (SoilAnalysisLayer layer : layers) {
            String name = name(layer);
            if (SampleField.of(report, layer, multiSample) == null) {
                pending.add("A " + name + " não está ligada a um talhão: o laudo tem várias amostras e cada uma "
                        + "pode ser de um talhão. Ligue na revisão do laudo.");
            } else if (!isUsable(layer)) {
                pending.add("A " + name + " tem teores que não batem com o laudo ou fora do plausível: revise "
                        + "a camada antes de calcular.");
            } else if (sample(layer).isEmpty()) {
                pending.add("A " + name + " não tem Ca, Mg, K e H+Al lidos: complete na revisão do laudo.");
            } else {
                usable.add(layer);
            }
        }

        Set<Long> fieldsWithSurface = new HashSet<>();
        Set<Long> fieldsWithSubsurface = new HashSet<>();
        for (SoilAnalysisLayer layer : usable) {
            FieldContext context = contexts.computeIfAbsent(SampleField.of(report, layer, multiSample),
                    fieldId -> fieldContext(fieldId, userId));
            try {
                SoilSample sample = sample(layer).orElseThrow();
                CalculationOrigin origin = CalculationOrigin.automatic(layer.getId());
                generated.add(saved(AgronomicMethod.SOIL_FERTILITY_INDICES, layer,
                        saveService.saveFertilityIndices(context.fieldId(), sample, origin, userId)));
                generated.add(saved(AgronomicMethod.CATION_BALANCE, layer,
                        saveService.saveCationBalance(context.fieldId(), sample, origin, userId)));
                if (isDepth(layer, 0, 20)) {
                    fieldsWithSurface.add(context.fieldId());
                    liming(context, layer, sample, userId, generated, pending);
                }
                if (isDepth(layer, 20, 40)) {
                    fieldsWithSubsurface.add(context.fieldId());
                    gypsum(context, layer, sample, userId, generated, pending);
                }
            } catch (AgroCalculationBusinessException e) {
                // Uma calculadora recusou os teores desta camada (ex.: CTC zero): as outras seguem.
                // Só a exceção de negócio, lançada antes de qualquer gravação; erro de banco continua desfazendo tudo.
                log.warn("Diagnóstico do laudo {}: camada {} recusada pela calculadora: {}", soilAnalysisId,
                        layer.getId(), e.getMessage());
                pending.add("A " + name(layer) + " teve um cálculo recusado: " + e.getMessage());
            }
        }

        // Calagem e gesso dependem da profundidade da amostra: sem ela, diz o que falta em vez de calar.
        for (FieldContext context : contexts.values()) {
            if (!fieldsWithSurface.contains(context.fieldId())) {
                pending.add("Calagem: nenhuma camada de 0 a 20 cm usável no laudo; informe a profundidade da "
                        + "amostra na revisão do laudo.");
            }
            if (!fieldsWithSubsurface.contains(context.fieldId()) && context.region().getGypsumMethod() != null) {
                pending.add("Gesso: nenhuma camada de 20 a 40 cm usável no laudo; informe a profundidade da "
                        + "amostra na revisão do laudo.");
            }
        }

        log.info("Diagnóstico do laudo gerado: soilAnalysisId={}, cálculos={}, pendências={}",
                soilAnalysisId, generated.size(), pending.size());
        return new SoilDiagnosis(generated, pending);
    }

    private FieldContext fieldContext(Long fieldId, String userId) {
        Field field = fieldFacade.findFieldById(fieldId, userId);
        Farm farm = farmFacade.findFarmById(field.getFarmId(), userId);
        SoilRegion region = SoilRegion.ofUf(farm.getState());
        return new FieldContext(fieldId, field.getArea(), field.getCurrentCrop(), region,
                cropDefaultsResolver.resolve(region, field.getCurrentCrop()));
    }

    /** OK ou NOT_POSSIBLE (sem índice impresso para conferir; a origem grava "não conferida"). */
    private static boolean isUsable(SoilAnalysisLayer layer) {
        return layer.getConsistencyStatus() == ConsistencyStatus.OK
                || layer.getConsistencyStatus() == ConsistencyStatus.NOT_POSSIBLE;
    }

    private void liming(FieldContext context, SoilAnalysisLayer layer, SoilSample sample, String userId,
            List<Generated> generated, List<String> pending) {
        CropDefaults.LimingTarget target = context.defaults().liming();
        CalculationOrigin origin = CalculationOrigin.automatic(layer.getId());
        LimeApplication application = LimeApplication.standard();
        if (context.region().getLimingMethod() == AgronomicMethod.LIMING_SMP_INDEX) {
            if (target == null || target.targetPh() == null) {
                pending.add("Calagem: " + reason(context));
            } else if (layer.getSmpIndex() == null) {
                pending.add("Calagem: a " + name(layer) + " não tem índice SMP lido, e no RS e em SC a dose sai "
                        + "da tabela do SMP.");
            } else {
                generated.add(saved(AgronomicMethod.LIMING_SMP_INDEX, layer, saveService.saveSmpLiming(
                        context.fieldId(), new SmpLimingDomainRequest(layer.getSmpIndex(), target.targetPh(),
                                MANUAL_PRNT, context.area(), application),
                        origin, userId)));
            }
            return;
        }
        if (context.region() == SoilRegion.UNDEFINED || target == null || target.targetBaseSaturation() == null) {
            pending.add("Calagem: " + reason(context));
            return;
        }
        generated.add(saved(AgronomicMethod.LIMING_BASE_SATURATION, layer, saveService.saveLiming(context.fieldId(),
                new LimingRequirementDomainRequest(sample, BigDecimal.valueOf(target.targetBaseSaturation()),
                        MANUAL_PRNT, context.area(), application),
                origin, userId)));
    }

    private void gypsum(FieldContext context, SoilAnalysisLayer layer, SoilSample sample, String userId,
            List<Generated> generated, List<String> pending) {
        AgronomicMethod method = context.region().getGypsumMethod();
        if (method == null) {
            pending.add("Gesso: a região da fazenda não tem método de gesso calibrado na calculadora.");
            return;
        }
        if (layer.getClayPercent() == null) {
            pending.add("Gesso: a " + name(layer) + " não tem argila lida.");
            return;
        }
        CropDefaults.GypsumCrop crop = context.defaults().gypsum();
        if (crop == null) {
            pending.add("Gesso: " + reason(context));
            return;
        }
        // m% da própria camada de 20-40 cm, pela mesma regra dos índices.
        BigDecimal aluminumSaturation = indicesCalculator.calculate(sample).aluminumSaturation();
        CalculationOrigin origin = CalculationOrigin.automatic(layer.getId());
        if (method == AgronomicMethod.GYPSUM_BOLETIM_100) {
            generated.add(saved(method, layer, saveService.saveBoletim100Gypsum(context.fieldId(),
                    new Boletim100GypsumDomainRequest(layer.getClayPercent(), ClayUnit.PERCENT,
                            crop.boletim100Crop(), aluminumSaturation, layer.getCalcium(), CationUnit.CMOLC_DM3,
                            context.area()),
                    origin, userId)));
            return;
        }
        if (crop.cropCycleType() == null) {
            pending.add("Gesso: " + crop.cycleReason());
            return;
        }
        generated.add(saved(method, layer, saveService.saveGypsum(context.fieldId(),
                new GypsumRequirementDomainRequest(layer.getClayPercent(), ClayUnit.PERCENT, crop.cropCycleType(),
                        aluminumSaturation, layer.getCalcium(), CationUnit.CMOLC_DM3, context.area()),
                origin, userId)));
    }

    /** Por que a cultura não deu alvo: o motivo da CALC-09, ou a falta de cultura. */
    private static String reason(FieldContext context) {
        String reason = context.defaults().limingReason();
        return reason != null ? reason : "a cultura do talhão não dá alvo para esta região.";
    }

    /** Ca, Mg, K e H+Al lidos: o mínimo da soma de bases e da CTC. O laudo já vem em cmolc/dm3. */
    private static Optional<SoilSample> sample(SoilAnalysisLayer layer) {
        if (layer.getCalcium() == null || layer.getMagnesium() == null || layer.getPotassium() == null
                || layer.getPotentialAcidity() == null) {
            return Optional.empty();
        }
        return Optional.of(new SoilSample(layer.getCalcium(), layer.getMagnesium(), layer.getPotassium(),
                layer.getSodium(), layer.getAluminum(), layer.getPotentialAcidity(), CationUnit.CMOLC_DM3));
    }

    private static boolean isDepth(SoilAnalysisLayer layer, int from, int to) {
        return Integer.valueOf(from).equals(layer.getDepthFromCm()) && Integer.valueOf(to).equals(layer.getDepthToCm());
    }

    private static String name(SoilAnalysisLayer layer) {
        return SoilReportOrigin.describeLayer(layer.getDepthFromCm(), layer.getDepthToCm(), layer.getSampleLabel(),
                layer.getRowIndex());
    }

    private static Generated saved(AgronomicMethod method, SoilAnalysisLayer layer, SoilCalculation calculation) {
        return new Generated(method, calculation.getId(), name(layer));
    }
}
