package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.BufferCapacitySource;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.CorrectionCosts;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingSteps;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSampleSteps;

/**
 * Necessidade de calagem pela neutralização do Al3+ e elevação de Ca2+ + Mg2+,
 * o método de Minas Gerais (ALVAREZ V. & RIBEIRO, 5ª Aproximação, CFSEMG 1999):
 *
 * NC = Y × [Al − (mt × t / 100)] + [X − (Ca + Mg)]
 *
 * A primeira parcela (CA) corrige a acidez até a saturação por Al que a cultura
 * tolera; a segunda (CD) supre o Ca+Mg que ela exige. Cada parcela vale no
 * mínimo zero: Al abaixo do tolerado não desconta o Ca+Mg que falta, como a UFV
 * aplica o método (ver as premissas do AgronomicMethod).
 *
 * A conta roda em precisão plena (DECIMAL64) — a interpolação do Y e o PRNT são
 * as únicas divisões — e só o resultado é arredondado (NBR 5891).
 */
public class AluminumCalciumMagnesiumLimingCalculator {

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_REMAINING_PHOSPHORUS = new BigDecimal("60");
    private static final BigDecimal MAX_REQUIRED_CALCIUM_MAGNESIUM = new BigDecimal("5");
    private static final int DOSE_SCALE = 2;
    private static final int FACTOR_SCALE = 4;
    private static final String REFERENCE = "5ª Aproximação (CFSEMG, 1999), cap. 8";
    private static final String TONS = "t/ha";

    /**
     * Quadros de Y do manual (cap. 8, p. 47), como pares (limite, Y) das faixas.
     * Dentro da faixa, interpolação linear — é o que o exemplo resolvido do manual
     * faz (p. 51: P-rem 9,4 → Y 2,96; argila 60 → Y 3,0). As equações contínuas
     * que o manual também oferece dariam 2,92 e 3,02 e não reproduzem o exemplo.
     */
    private static final BigDecimal[][] REMAINING_PHOSPHORUS_TABLE = {
            { d("0"), d("4.0") }, { d("4"), d("3.5") }, { d("10"), d("2.9") }, { d("19"), d("2.0") },
            { d("30"), d("1.2") }, { d("44"), d("0.5") }, { d("60"), d("0.0") } };
    private static final BigDecimal[][] CLAY_TABLE = {
            { d("0"), d("0.0") }, { d("15"), d("1.0") }, { d("35"), d("2.0") }, { d("60"), d("3.0") },
            { d("100"), d("4.0") } };

    public AluminumCalciumMagnesiumLiming calculate(AluminumCalciumMagnesiumLimingDomainRequest request) {
        SoilSample sample = requireSampleWithAluminum(request.sample());
        LimingCrop crop = request.crop();
        // Valor digitado vence o da cultura: o manual admite que faltam calibrações (p. 45).
        BigDecimal informedMt = request.maxAluminumSaturation() != null ? request.maxAluminumSaturation()
                : crop == null ? null : BigDecimal.valueOf(crop.getMaxAluminumSaturation());
        BigDecimal mt = informedMt == null
                ? BigDecimal.ZERO
                : requireWithin(informedMt, BigDecimal.ZERO, ONE_HUNDRED,
                        "Saturação por Al tolerada (mt) fora da faixa de 0 a 100%");
        BigDecimal x = requireRequiredCalciumMagnesium(request.requiredCalciumMagnesium() != null
                ? request.requiredCalciumMagnesium()
                : crop == null ? null : crop.getRequiredCalciumMagnesium());
        BigDecimal prnt = requirePrnt(request.limestonePrnt());

        BufferCapacity y = bufferCapacity(request.remainingPhosphorus(), request.clayPercent());
        BigDecimal aluminum = sample.unit().toCmolcPerDm3(sample.aluminum());
        BigDecimal calciumMagnesium = sample.unit().toCmolcPerDm3(sample.calcium())
                .add(sample.unit().toCmolcPerDm3(sample.magnesium()));
        BigDecimal effectiveCec = sample.effectiveCec();

        BigDecimal toleratedAluminum = mt.multiply(effectiveCec).divide(ONE_HUNDRED);
        BigDecimal acidityCorrection = y.value().multiply(aluminum.subtract(toleratedAluminum)).max(BigDecimal.ZERO);
        BigDecimal deficiencyCorrection = x.subtract(calciumMagnesium).max(BigDecimal.ZERO);
        BigDecimal requirement = acidityCorrection.add(deficiencyCorrection);

        BigDecimal correctionFactor = ONE_HUNDRED.divide(prnt, PRECISION);
        BigDecimal doseNumerator = requirement.multiply(ONE_HUNDRED);
        BigDecimal referenceDose = doseNumerator.divide(prnt, PRECISION);
        LimeApplication application = request.application() == null
                ? LimeApplication.standard()
                : request.application();
        // Uma divisão só até a dose: sem dízima no meio, o empate exato fica exato.
        BigDecimal exactDose = application.apply(doseNumerator, prnt);
        BigDecimal dose = exactDose.setScale(DOSE_SCALE, AgronomicRounding.MODE);
        BigDecimal total = request.areaHectares() == null
                ? null
                : dose.multiply(request.areaHectares()).setScale(DOSE_SCALE, AgronomicRounding.MODE);

        List<CalculationStep> steps = new ArrayList<>(SoilSampleSteps.conversion(sample));
        steps.add(y.step());
        if (informedMt == null) {
            steps.add(new CalculationStep("Saturação por Al tolerada (mt)", "mt informado ou da cultura (Quadro 8.1)",
                    "sem cultura e sem mt informado: mt = 0, todo o Al é neutralizado", BigDecimal.ZERO, "%",
                    REFERENCE));
        }
        steps.add(SoilSampleSteps.sumOfBases(sample));
        steps.addAll(SoilSampleSteps.effectiveCec(sample));
        steps.add(new CalculationStep("Correção da acidez (CA)", "CA = Y × [Al − (mt × t / 100)], no mínimo 0",
                operand(y.value()) + " × [" + operand(aluminum) + " − (" + operand(mt) + " × "
                        + operand(effectiveCec) + " / 100)] = " + zeroFloor(
                                y.value().multiply(aluminum.subtract(toleratedAluminum)), "Al já dentro do tolerado"),
                AgronomicRounding.round(acidityCorrection, DOSE_SCALE), TONS, REFERENCE));
        steps.add(new CalculationStep("Correção da deficiência de Ca e Mg (CD)", "CD = X − (Ca + Mg), no mínimo 0",
                operand(x) + " − " + operand(calciumMagnesium) + " = "
                        + zeroFloor(x.subtract(calciumMagnesium), "Ca+Mg já atende a cultura"),
                AgronomicRounding.round(deficiencyCorrection, DOSE_SCALE), TONS, REFERENCE));
        steps.add(new CalculationStep("Necessidade de calagem (NC)", "NC = CA + CD (PRNT 100%)",
                operand(acidityCorrection) + " + " + operand(deficiencyCorrection) + " = "
                        + rounded(requirement, DOSE_SCALE),
                AgronomicRounding.round(requirement, DOSE_SCALE), TONS, REFERENCE));
        steps.add(new CalculationStep("Fator do PRNT (f)", "f = 100 / PRNT",
                "100 / " + operand(prnt) + " = " + operand(correctionFactor),
                AgronomicRounding.round(correctionFactor, FACTOR_SCALE), null, REFERENCE));
        steps.add(new CalculationStep("Dose para o PRNT informado", "dose = NC × f",
                operand(requirement) + " × " + operand(correctionFactor) + " = " + rounded(referenceDose, DOSE_SCALE),
                AgronomicRounding.round(referenceDose, DOSE_SCALE), TONS, REFERENCE));
        steps.addAll(LimingSteps.adjustment(referenceDose, application, exactDose));
        steps.addAll(LimingSteps.areaTotal(dose, request.areaHectares()));
        CorrectionCosts.Priced priced = CorrectionCosts.lime(request.price(), prnt, dose, total);
        steps.addAll(priced.steps());

        return new AluminumCalciumMagnesiumLiming(
                AgronomicRounding.round(y.value(), DOSE_SCALE), y.source(),
                AgronomicRounding.round(effectiveCec, DOSE_SCALE), mt, x,
                AgronomicRounding.round(acidityCorrection, DOSE_SCALE),
                AgronomicRounding.round(deficiencyCorrection, DOSE_SCALE),
                AgronomicRounding.round(requirement, DOSE_SCALE), prnt,
                AgronomicRounding.round(correctionFactor, DOSE_SCALE),
                AgronomicRounding.round(referenceDose, DOSE_SCALE),
                application, dose, total, crop, cropWarnings(crop, dose), priced.cost(), List.copyOf(steps),
                AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM);
    }

    /** Observação do Quadro 8.1 e, se a dose passar do limite por aplicação, o aviso de parcelar. */
    private static List<String> cropWarnings(LimingCrop crop, BigDecimal dose) {
        if (crop == null) {
            return List.of();
        }
        List<String> warnings = new ArrayList<>();
        BigDecimal limit = crop.getMaxDosePerApplicationTons();
        if (limit != null && dose.compareTo(limit) > 0) {
            warnings.add("O Quadro 8.1 indica não aplicar mais de " + operand(limit) + " t/ha de calcário por "
                    + "aplicação em " + crop.getLabel().toLowerCase() + "; a dose calculada ("
                    + operand(dose) + " t/ha) passa disso — parcele.");
        }
        if (crop.getNote() != null) {
            warnings.add(crop.getNote() + " (Quadro 8.1).");
        }
        return List.copyOf(warnings);
    }

    private record BufferCapacity(BigDecimal value, BufferCapacitySource source, CalculationStep step) {
    }

    /**
     * Y pelo P-remanescente quando o laudo traz (o manual o prefere: capta a
     * mineralogia e a matéria orgânica, não só a argila); senão, pela argila.
     */
    private static BufferCapacity bufferCapacity(BigDecimal remainingPhosphorus, BigDecimal clayPercent) {
        if (remainingPhosphorus != null) {
            BigDecimal p = requireWithin(remainingPhosphorus, BigDecimal.ZERO, MAX_REMAINING_PHOSPHORUS,
                    "P-remanescente fora do quadro de Y (0 a 60 mg/L)");
            return interpolated(REMAINING_PHOSPHORUS_TABLE, p, BufferCapacitySource.REMAINING_PHOSPHORUS,
                    "P-rem", " mg/L");
        }
        if (clayPercent != null) {
            BigDecimal a = requireWithin(clayPercent, BigDecimal.ZERO, ONE_HUNDRED,
                    "Argila fora da faixa de 0 a 100%");
            return interpolated(CLAY_TABLE, a, BufferCapacitySource.CLAY, "argila", "%");
        }
        throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                "Informe o P-remanescente ou a argila para estimar o Y");
    }

    /** Interpolação linear na faixa do quadro que contém o valor; a fita mostra a faixa usada. */
    private static BufferCapacity interpolated(BigDecimal[][] table, BigDecimal value, BufferCapacitySource source,
            String name, String unit) {
        int band = 0;
        while (band < table.length - 2 && value.compareTo(table[band + 1][0]) > 0) {
            band++;
        }
        BigDecimal x0 = table[band][0];
        BigDecimal x1 = table[band + 1][0];
        BigDecimal y0 = table[band][1];
        BigDecimal y1 = table[band + 1][1];
        BigDecimal y = y0.add(value.subtract(x0).multiply(y1.subtract(y0)).divide(x1.subtract(x0), PRECISION));
        String substitution = name + " " + operand(value) + unit + " na faixa " + operand(x0) + " a " + operand(x1)
                + unit + " (Y " + operand(y0) + " a " + operand(y1) + "): " + operand(y0) + " + (" + operand(value)
                + " − " + operand(x0) + ") × (" + operand(y1) + " − " + operand(y0) + ") / (" + operand(x1) + " − "
                + operand(x0) + ") = " + rounded(y, DOSE_SCALE);
        return new BufferCapacity(y, source, new CalculationStep("Capacidade-tampão da acidez (Y)",
                "Y interpolado no quadro de Y por " + name + " do manual", substitution,
                AgronomicRounding.round(y, DOSE_SCALE), null, REFERENCE + ", p. 47"));
    }

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** Mostra a conta como ela dá e, se negativa, que a parcela vale zero. */
    private static String zeroFloor(BigDecimal exact, String reason) {
        return exact.signum() < 0
                ? operand(exact) + " → 0 (" + reason + ")"
                : rounded(exact, DOSE_SCALE);
    }

    private static SoilSample requireSampleWithAluminum(SoilSample sample) {
        if (sample == null) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Dado obrigatório ausente: sample");
        }
        if (sample.aluminum() == null) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "O método exige o alumínio trocável (Al) separado no laudo");
        }
        return sample;
    }

    private static BigDecimal requireRequiredCalciumMagnesium(BigDecimal x) {
        if (x == null) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Informe o X (Ca+Mg exigido pela cultura)");
        }
        if (x.signum() <= 0 || x.compareTo(MAX_REQUIRED_CALCIUM_MAGNESIUM) > 0) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "X (Ca+Mg exigido) fora da faixa de 0 a 5 cmolc/dm³: " + x);
        }
        return x;
    }

    private static BigDecimal requirePrnt(BigDecimal prnt) {
        if (prnt == null) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Dado obrigatório ausente: limestonePrnt");
        }
        if (prnt.signum() <= 0) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "PRNT do calcário deve ser maior que zero: " + prnt);
        }
        return prnt;
    }

    private static BigDecimal requireWithin(BigDecimal value, BigDecimal min, BigDecimal max, String message) {
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    message + ": " + value);
        }
        return value;
    }
}
