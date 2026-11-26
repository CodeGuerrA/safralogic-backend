package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.CorrectionCosts;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SubsoilGypsumCriterion;
import com.safralogic.backend.modules.agrocalculator.domain.model.SubsoilGypsumCriterion.Indication;

/**
 * Gesso agrícola pelo Boletim 100 (RAIJ et al., IAC, 2. ed., 1996), a alternativa
 * paulista à Circular Técnica 32. Item 6.4: "NG = 6 x argila; onde, NG é a
 * necessidade de gesso em kg/ha, e o teor de argila é dado em g/kg", indicada com
 * Ca2+ abaixo de 4 mmolc/dm3 e/ou saturação de alumínio acima de 40% na camada de
 * 20-40 cm (50% para café e alfafa - ver Boletim100GypsumCrop).
 *
 * Classe própria, como a da CT 32: nenhum consumidor escolhe o método de gesso em
 * tempo de execução (cada um tem seu endpoint), então uma interface comum não
 * simplificaria nada. O que as duas compartilham é o formato do critério
 * (SubsoilGypsumCriterion); os limites são de cada manual.
 *
 * Como na CT 32, a dose sai mesmo sem indicação: o agrônomo quer o número de
 * referência antes de decidir amostrar a subsuperfície.
 */
public class Boletim100GypsumCalculator {

    private static final BigDecimal CLAY_FACTOR = new BigDecimal("6");
    private static final BigDecimal MIN_CALCIUM_MMOLC = new BigDecimal("4");
    private static final int DOSE_SCALE = 0;
    private static final String SOURCE = "Boletim 100 (IAC, 1996), item 6.4";
    private static final String UNDETERMINED_REASON =
            "Sem dados da camada subsuperficial. Amostre 20-40 cm e informe saturação por alumínio ou cálcio.";

    public GypsumRequirement calculate(Boletim100GypsumDomainRequest request) {
        BigDecimal clayGramsPerKg = clayGramsPerKilogram(request);
        Boletim100GypsumCrop crop = request.crop() == null ? Boletim100GypsumCrop.GENERAL : request.crop();
        SubsoilGypsumCriterion criterion = new SubsoilGypsumCriterion(crop.getMaxAluminumSaturation(),
                MIN_CALCIUM_MMOLC, CationUnit.MMOLC_DM3, UNDETERMINED_REASON, "na camada de 20-40 cm");

        BigDecimal exactDose = CLAY_FACTOR.multiply(clayGramsPerKg);
        BigDecimal dosePerHectare = AgronomicRounding.round(exactDose, DOSE_SCALE);
        BigDecimal totalKg = request.areaHectares() == null
                ? null
                : AgronomicRounding.round(dosePerHectare.multiply(request.areaHectares()), DOSE_SCALE);
        Indication indication = criterion.evaluate(request.subsurfaceAluminumSaturation(),
                request.subsurfaceCalcium(), request.calciumUnit());

        CorrectionCosts.Priced priced = CorrectionCosts.gypsum(request.price(), dosePerHectare, totalKg);
        List<CalculationStep> steps = new ArrayList<>(
                steps(request, clayGramsPerKg, criterion, indication, exactDose, dosePerHectare));
        steps.addAll(priced.steps());

        return new GypsumRequirement(dosePerHectare, totalKg, indication.recommendation(), indication.reason(),
                priced.cost(), List.copyOf(steps), AgronomicMethod.GYPSUM_BOLETIM_100);
    }

    /** Fita na ordem do Boletim 100: argila em g/kg (se veio em %), indicação, NG e total. */
    private static List<CalculationStep> steps(Boletim100GypsumDomainRequest request, BigDecimal clayGramsPerKg,
            SubsoilGypsumCriterion criterion, Indication indication, BigDecimal exactDose,
            BigDecimal dosePerHectare) {
        List<CalculationStep> steps = new ArrayList<>();
        if (request.clayUnit() != ClayUnit.G_KG) {
            steps.add(new CalculationStep("Argila em g/kg", "argila (g/kg) = argila (%) × 10",
                    operand(request.clayContent()) + " × 10 = " + operand(clayGramsPerKg),
                    clayGramsPerKg, "g/kg", null));
        }
        steps.add(new CalculationStep("Indicação do gesso", criterion.formula(), indication.stepText(), null, null,
                SOURCE));
        steps.add(new CalculationStep("Necessidade de gesso (NG)", "NG = 6 × argila (g/kg)",
                "6 × " + operand(clayGramsPerKg) + " = " + rounded(exactDose, DOSE_SCALE),
                dosePerHectare, "kg/ha", SOURCE));
        if (request.areaHectares() != null) {
            BigDecimal exactTotal = dosePerHectare.multiply(request.areaHectares());
            steps.add(new CalculationStep("Total para a área", "Total = NG × área",
                    result(dosePerHectare, DOSE_SCALE) + " × " + operand(request.areaHectares()) + " = "
                            + rounded(exactTotal, DOSE_SCALE),
                    AgronomicRounding.round(exactTotal, DOSE_SCALE), "kg", null));
        }
        return List.copyOf(steps);
    }

    private static BigDecimal clayGramsPerKilogram(Boletim100GypsumDomainRequest request) {
        if (request.clayContent() == null) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Dado obrigatório ausente: clayContent");
        }
        if (request.clayContent().signum() < 0) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "Teor de argila negativo não é válido: " + request.clayContent());
        }
        ClayUnit unit = request.clayUnit() == null ? ClayUnit.PERCENT : request.clayUnit();
        return unit.toGramsPerKilogram(request.clayContent());
    }
}
