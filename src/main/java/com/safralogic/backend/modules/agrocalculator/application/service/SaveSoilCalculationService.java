package com.safralogic.backend.modules.agrocalculator.application.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationSavePort;
import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.service.FindSoilAnalysisLayerService.LayerWithReport;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

import com.safralogic.backend.shared.sync.IdempotentCreation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Grava o cálculo no histórico do talhão.
 *
 * O resultado NUNCA vem do cliente: o serviço recalcula a partir da entrada
 * antes de gravar. Aceitar um resultado pronto permitiria registrar uma dose
 * que nenhuma fórmula produziu, e o histórico existe justamente para provar o
 * contrário.
 *
 * O dono do talhão é verificado pela facade do módulo Field, que valida a
 * fazenda do usuário - sem isso, qualquer autenticado gravaria em talhão
 * alheio.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SaveSoilCalculationService {

    /**
     * Mapper próprio do snapshot: com USE_BIG_DECIMAL_FOR_FLOATS, uma dose de
     * 3.00 t/ha continua 3.00 no histórico em vez de virar 3.0 - a escala faz
     * parte da recomendação.
     */
    private static final ObjectMapper SNAPSHOT_MAPPER = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    private static final TypeReference<Map<String, Object>> SNAPSHOT_TYPE = new TypeReference<>() {
    };

    private final FieldModuleFacade fieldModuleFacade;
    private final CycleFindPort cycleFindPort;
    private final SoilCalculationSavePort savePort;
    private final SoilCalculationFindPort findPort;
    private final SoilAnalysisModuleFacade soilAnalysisModuleFacade;
    private final SoilFertilityIndicesCalculator soilFertilityIndicesCalculator;
    private final LimingRequirementCalculator limingRequirementCalculator;
    private final GypsumRequirementCalculator gypsumRequirementCalculator;
    private final Boletim100GypsumCalculator boletim100GypsumCalculator;
    private final SmpLimingCalculator smpLimingCalculator;
    private final CationBalanceCalculator cationBalanceCalculator;
    private final AluminumCalciumMagnesiumLimingCalculator aluminumCalciumMagnesiumLimingCalculator;

    public SoilCalculation saveFertilityIndices(Long fieldId, SoilSample sample, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.SOIL_FERTILITY_INDICES,
                sample, soilFertilityIndicesCalculator.calculate(sample));
    }

    public SoilCalculation saveCationBalance(Long fieldId, SoilSample sample, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.CATION_BALANCE,
                sample, cationBalanceCalculator.calculate(sample));
    }

    public SoilCalculation saveLiming(Long fieldId, LimingRequirementDomainRequest request, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.LIMING_BASE_SATURATION,
                request, limingRequirementCalculator.calculate(request));
    }

    public SoilCalculation saveAluminumCalciumMagnesiumLiming(Long fieldId,
            AluminumCalciumMagnesiumLimingDomainRequest request, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM,
                request, aluminumCalciumMagnesiumLimingCalculator.calculate(request));
    }

    public SoilCalculation saveSmpLiming(Long fieldId, SmpLimingDomainRequest request, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.LIMING_SMP_INDEX,
                request, smpLimingCalculator.calculate(request));
    }

    public SoilCalculation saveGypsum(Long fieldId, GypsumRequirementDomainRequest request, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.GYPSUM_CLAY_CONTENT,
                request, gypsumRequirementCalculator.calculate(request));
    }

    public SoilCalculation saveBoletim100Gypsum(Long fieldId, Boletim100GypsumDomainRequest request, CalculationOrigin origin,
            String userId) {
        return persist(fieldId, origin, userId, AgronomicMethod.GYPSUM_BOLETIM_100,
                request, boletim100GypsumCalculator.calculate(request));
    }

    private SoilCalculation persist(Long fieldId, CalculationOrigin origin, String userId, AgronomicMethod method,
            Object input, Object result) {
        fieldModuleFacade.findFieldById(fieldId, userId);
        SoilReportOrigin reportOrigin = reportOrigin(fieldId, origin.soilAnalysisLayerId(), userId);

        // Sem ciclo ativo o cálculo continua válido; só perde o vínculo com a safra.
        Long cycleId = cycleFindPort.findActiveByFieldId(fieldId)
                .map(cycle -> cycle.getId())
                .orElse(null);

        // Com clientRequestId o reenvio devolve o cálculo da primeira vez; em outro talhão, 409.
        // O servidor já recalculou acima: o resultado que o app vê é sempre o gravado. Sem
        // @Transactional de propósito (ver IdempotentCreation).
        SoilCalculation saved = IdempotentCreation.run(origin.clientRequestId(),
                () -> findPort.findByCreatorAndClientRequestId(userId, origin.clientRequestId()),
                existing -> existing.isFromField(fieldId),
                () -> savePort.save(SoilCalculation.of(
                        fieldId, cycleId, method, toSnapshot(input), toResultSnapshot(result), reportOrigin, userId)
                        .toBuilder().generatedAutomatically(origin.generatedAutomatically())
                        .clientRequestId(origin.clientRequestId()).build()))
                .value();

        log.info("Cálculo agronômico gravado: id={}, fieldId={}, método={}",
                saved.getId(), fieldId, method);
        return saved;
    }

    /**
     * A camada do laudo de onde vieram os teores, copiada para o cálculo. A posse é
     * conferida pelo módulo de laudos; aqui, que o laudo é deste talhão — senão o
     * documento atribuiria a recomendação ao laudo de outra área.
     */
    private SoilReportOrigin reportOrigin(Long fieldId, Long soilAnalysisLayerId, String userId) {
        if (soilAnalysisLayerId == null) {
            return null;
        }
        LayerWithReport found = soilAnalysisModuleFacade.findLayer(soilAnalysisLayerId, userId);
        SoilAnalysis report = found.report();
        // Amostra ligada a um talhão (EXT-09) vale para ele; as demais, para o talhão do laudo.
        Long layerFieldId = found.layer().getFieldId() != null ? found.layer().getFieldId() : report.getFieldId();
        if (!fieldId.equals(layerFieldId)) {
            throw new AgroCalculationBusinessException(AgroCalculationErrorCode.SOIL_CALCULATION_ORIGIN_MISMATCH,
                    "A camada " + soilAnalysisLayerId + " é de um laudo de outro talhão");
        }
        SoilAnalysisLayer layer = found.layer();
        // Conferida quando os índices impressos batem (OK); NOT_POSSIBLE: o laudo não trouxe o que conferir.
        Boolean crossChecked = layer.getConsistencyStatus() == null ? null
                : layer.getConsistencyStatus() == ConsistencyStatus.OK;
        return new SoilReportOrigin(report.getId(), layer.getId(), report.getFileName(), report.getLabName(),
                layer.getDepthFromCm(), layer.getDepthToCm(), layer.getSampleLabel(), layer.getRowIndex(),
                crossChecked);
    }

    private static Map<String, Object> toSnapshot(Object value) {
        return SNAPSHOT_MAPPER.convertValue(value, SNAPSHOT_TYPE);
    }

    /** O método já tem colunas próprias no registro; repeti-lo dentro do resultado é ruído. */
    private static Map<String, Object> toResultSnapshot(Object result) {
        Map<String, Object> snapshot = toSnapshot(result);
        snapshot.remove("method");
        return snapshot;
    }
}
