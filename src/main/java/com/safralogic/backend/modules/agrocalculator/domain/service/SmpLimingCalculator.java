package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.CorrectionCosts;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingSteps;
import com.safralogic.backend.modules.agrocalculator.domain.model.LowBufferLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

/**
 * Necessidade de calcário pelo índice SMP — método oficial do RS e de SC.
 *
 * A dose não é fórmula: é tabelada. Os valores abaixo são a Tabela 5.2 do
 * Manual de Calagem e Adubação para os Estados do RS e de SC (CQFS-RS/SC,
 * 11. ed., 2016, p. 70), transcrita na íntegra — os mesmos valores da Tabela
 * 6.2 da 10. ed. (2004). Cada linha traz a dose para pH em água 5,5, 6,0 e
 * 6,5, sempre com PRNT 100%.
 *
 * A primeira linha do manual é "≤ 4,4": vale para todo índice até 4,4. A
 * última (7,1) já é zero nas três colunas, então acima dela não há calcário a
 * indicar pelo método.
 */
public class SmpLimingCalculator {

    /** Tabela 5.2 do manual: índice SMP -> dose (t/ha, PRNT 100%) para pH 5,5 / 6,0 / 6,5. */
    private static final Map<String, BigDecimal[]> SMP_TABLE = buildTable();

    private static final BigDecimal SMP_MIN = new BigDecimal("4.4");
    private static final BigDecimal SMP_MAX = new BigDecimal("7.1");
    /**
     * Manual 2016, p. 71: solos com baixo poder tampão (arenosos e/ou pobres em
     * matéria orgânica), "geralmente com índice SMP maior que 6,3", podem ter a
     * dose subestimada pela tabela.
     */
    private static final BigDecimal LOW_BUFFER_SMP_THRESHOLD = new BigDecimal("6.3");
    private static final String LOW_BUFFER_WARNING =
            "Índice SMP acima de 6,3: se o solo for arenoso ou pobre em matéria orgânica, a "
                    + "tabela pode subestimar a dose. Nesses solos o manual indica calcular pela "
                    + "matéria orgânica e pelo Al trocável.";
    /**
     * Manual 2016, item 5.2.1 (p. 72), para esses solos: NC (t/ha, PRNT 100%, 0-20 cm)
     * = a + b × MO (%) + c × Al (cmolc/dm3), um trio por pH de referência.
     */
    private static final Map<TargetPh, LowBufferEquation> LOW_BUFFER_EQUATIONS = Map.of(
            TargetPh.PH_5_5, new LowBufferEquation("-0.653", "0.480", "1.937"),
            TargetPh.PH_6_0, new LowBufferEquation("-0.516", "0.805", "2.435"),
            TargetPh.PH_6_5, new LowBufferEquation("-0.122", "1.193", "2.713"));
    private static final String LOW_BUFFER_REFERENCE = "Manual RS/SC, 2016, item 5.2.1";

    private record LowBufferEquation(BigDecimal intercept, BigDecimal organicMatter, BigDecimal aluminum) {
        LowBufferEquation(String intercept, String organicMatter, String aluminum) {
            this(new BigDecimal(intercept), new BigDecimal(organicMatter), new BigDecimal(aluminum));
        }
    }
    /**
     * Tabela 5.3 do manual: no plantio direto consolidado, sem restrição na camada
     * de 10-20 cm, a dose é ¼ da indicada pelo SMP para pH 6,0, em superfície e
     * limitada a 5 t/ha (PRNT 100%). A proporção da profundidade não substitui
     * essa regra, então quem reduz a profundidade no SMP é avisado.
     */
    private static final String NO_TILL_WARNING =
            "Profundidade menor que 20 cm: no plantio direto consolidado, sem restrição na "
                    + "camada de 10-20 cm, o manual RS/SC indica ¼ da dose do SMP para pH em água 6,0, "
                    + "aplicada em superfície e limitada a 5 t/ha (PRNT 100%), e não a proporção da "
                    + "profundidade (Tabela 5.3). Não aplicar quando V for 65% ou mais e a saturação "
                    + "por Al menor que 10%.";
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final int FACTOR_SCALE = 4;
    private static final int TABLE_SCALE = 1;
    private static final String TABLE_REFERENCE = "Tabela 5.2 (Manual RS/SC, 2016)";
    private static final String MANUAL_REFERENCE = "Manual RS/SC, 2016";
    private static final int SCALE = 2;
    private static final RoundingMode MODE = AgronomicRounding.MODE;

    public SmpLiming calculate(SmpLimingDomainRequest request) {
        BigDecimal smp = request.smpIndex();
        TargetPh target = request.targetPh();
        BigDecimal prnt = request.limestonePrnt();

        if (smp == null || target == null) {
            throw new AgroCalculationInputException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Índice SMP e pH desejado são obrigatórios");
        }
        if (prnt == null || prnt.signum() <= 0) {
            throw new AgroCalculationInputException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "O PRNT do calcário deve ser maior que zero");
        }

        BigDecimal tabulatedDose = tabulatedDose(smp, target);
        // A dose é tabela × 100 / PRNT em uma divisão só. Arredondar o fator antes da
        // conta (6,3 t/ha com PRNT 138 dava 4,56) ou multiplicar pelo fator periódico
        // (5,4 × 1,041666… com PRNT 96 dava 5,63) deslocava o empate da NBR 5891.
        BigDecimal correctionFactor = ONE_HUNDRED.divide(prnt, PRECISION);
        BigDecimal doseNumerator = tabulatedDose.multiply(ONE_HUNDRED);
        BigDecimal referenceDose = doseNumerator.divide(prnt, PRECISION);
        LimeApplication application = request.application() == null
                ? LimeApplication.standard()
                : request.application();
        BigDecimal exactDose = application.apply(doseNumerator, prnt);
        BigDecimal dose = exactDose.setScale(SCALE, MODE);

        BigDecimal total = request.areaHectares() == null ? null
                : dose.multiply(request.areaHectares()).setScale(SCALE, MODE);

        List<CalculationStep> steps = new ArrayList<>(steps(smp, target, tabulatedDose, prnt, correctionFactor,
                referenceDose, application, exactDose, dose, request.areaHectares()));
        // O custo é o da dose da tabela e vem logo depois dela; a da equação segue no fim da fita.
        CorrectionCosts.Priced priced = CorrectionCosts.lime(request.price(), prnt, dose, total);
        steps.addAll(priced.steps());
        LowBufferLiming lowBuffer = lowBuffer(request, smp, target, prnt, correctionFactor, application, steps);

        return new SmpLiming(smp, target, tabulatedDose, prnt, correctionFactor.setScale(SCALE, MODE),
                referenceDose.setScale(SCALE, MODE), application, dose, total, lowBufferWarning(smp),
                noTillWarning(application), lowBuffer, priced.cost(), List.copyOf(steps),
                AgronomicMethod.LIMING_SMP_INDEX);
    }

    /**
     * A dose pelas equações de MO e Al, só onde o manual as liga aos solos pouco
     * tamponados (SMP acima de 6,3) e com os dois dados informados. Sai ao lado da
     * tabela, não no lugar dela: o manual fala de solos arenosos ou pobres em MO,
     * e a textura quem confere é o agrônomo. Os passos entram no fim da fita.
     */
    private static LowBufferLiming lowBuffer(SmpLimingDomainRequest request, BigDecimal smp, TargetPh target,
            BigDecimal prnt, BigDecimal correctionFactor, LimeApplication application, List<CalculationStep> steps) {
        BigDecimal organicMatter = request.organicMatterPercent();
        CationUnit unit = request.aluminumUnit() == null ? CationUnit.CMOLC_DM3 : request.aluminumUnit();
        BigDecimal aluminum = unit.toCmolcPerDm3(request.aluminum());
        requireNotNegative(organicMatter, "A matéria orgânica não pode ser negativa: ");
        requireNotNegative(aluminum, "O Al trocável não pode ser negativo: ");
        if (smp.compareTo(LOW_BUFFER_SMP_THRESHOLD) <= 0 || organicMatter == null || aluminum == null) {
            return null;
        }

        LowBufferEquation equation = LOW_BUFFER_EQUATIONS.get(target);
        BigDecimal exactRequirement = equation.intercept()
                .add(equation.organicMatter().multiply(organicMatter))
                .add(equation.aluminum().multiply(aluminum));
        // Calcário negativo não existe: o solo já está no pH de referência.
        BigDecimal requirement = exactRequirement.max(BigDecimal.ZERO);
        BigDecimal doseNumerator = requirement.multiply(ONE_HUNDRED);
        BigDecimal referenceDose = doseNumerator.divide(prnt, PRECISION);
        BigDecimal exactDose = application.apply(doseNumerator, prnt);
        BigDecimal dose = exactDose.setScale(SCALE, MODE);
        BigDecimal total = request.areaHectares() == null ? null
                : dose.multiply(request.areaHectares()).setScale(SCALE, MODE);

        String equationSubstitution = operand(equation.intercept()) + " + " + operand(equation.organicMatter())
                + " × " + operand(organicMatter) + " + " + operand(equation.aluminum()) + " × " + operand(aluminum)
                + " = " + (exactRequirement.signum() < 0
                        ? operand(exactRequirement) + " → negativo vale 0"
                        : rounded(exactRequirement, SCALE));
        steps.add(new CalculationStep("NC pela MO e pelo Al, em solo pouco tamponado",
                "NC = " + operand(equation.intercept()) + " + " + operand(equation.organicMatter()) + " × MO + "
                        + operand(equation.aluminum()) + " × Al (pH " + target.getLabel() + ")",
                equationSubstitution, requirement.setScale(SCALE, MODE), "t/ha (PRNT 100%)", LOW_BUFFER_REFERENCE));
        steps.add(new CalculationStep("Dose pela MO e pelo Al para o PRNT", "NC × f",
                operand(requirement) + " × " + operand(correctionFactor) + " = " + rounded(referenceDose, SCALE),
                referenceDose.setScale(SCALE, MODE), "t/ha", LOW_BUFFER_REFERENCE));
        steps.addAll(LimingSteps.adjustment("Quantidade pela MO e pelo Al a aplicar", referenceDose, application,
                exactDose));
        steps.addAll(LimingSteps.areaTotal("Total pela MO e pelo Al", dose, request.areaHectares()));

        return new LowBufferLiming(organicMatter, aluminum, requirement.setScale(SCALE, MODE),
                referenceDose.setScale(SCALE, MODE), dose, total);
    }

    private static void requireNotNegative(BigDecimal value, String message) {
        if (value != null && value.signum() < 0) {
            throw new AgroCalculationInputException(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    message + value);
        }
    }

    /**
     * Fita do SMP. O primeiro passo mostra a linha da Tabela 5.2 que foi usada — a
     * mesma escolhida por tableRow para a dose —, inclusive os extremos (≤ 4,4 e
     * acima de 7,1). Os passos de ajuste e total são os mesmos da calagem por V%.
     */
    private static List<CalculationStep> steps(BigDecimal smp, TargetPh target, BigDecimal tabulatedDose,
            BigDecimal prnt, BigDecimal correctionFactor, BigDecimal referenceDose, LimeApplication application,
            BigDecimal exactDose, BigDecimal dose, BigDecimal areaHectares) {
        List<CalculationStep> steps = new ArrayList<>();
        steps.add(new CalculationStep("Dose da Tabela 5.2", "dose tabelada (índice SMP, pH em água desejado)",
                tableSubstitution(smp, target, tabulatedDose), tabulatedDose, "t/ha (PRNT 100%)",
                TABLE_REFERENCE));
        steps.add(new CalculationStep("Fator do PRNT (f)", "f = 100 / PRNT",
                "100 / " + operand(prnt) + " = " + operand(correctionFactor),
                AgronomicRounding.round(correctionFactor, FACTOR_SCALE), null, MANUAL_REFERENCE));
        steps.add(new CalculationStep("Dose para o PRNT informado", "NC = dose tabelada × f",
                result(tabulatedDose, TABLE_SCALE) + " × " + operand(correctionFactor) + " = "
                        + rounded(referenceDose, SCALE),
                AgronomicRounding.round(referenceDose, SCALE), "t/ha", MANUAL_REFERENCE));
        steps.addAll(LimingSteps.adjustment(referenceDose, application, exactDose));
        steps.addAll(LimingSteps.areaTotal(dose, areaHectares));
        return List.copyOf(steps);
    }

    private static String tableSubstitution(BigDecimal smp, TargetPh target, BigDecimal tabulatedDose) {
        String printedSmp = result(smp, Math.max(1, smp.stripTrailingZeros().scale()));
        BigDecimal row = tableRow(smp);
        if (row == null) {
            return "SMP " + printedSmp + " acima da última linha (" + result(SMP_MAX, 1) + "): sem calcário";
        }
        String rowLabel = row.compareTo(SMP_MIN) == 0 ? "≤ " + result(SMP_MIN, 1) : result(row, 1);
        // O manual não define o arredondamento do SMP; o projeto segue a NBR 5891 e a fita diz quando o aplicou.
        boolean roundedToTheTenth = smp.compareTo(SMP_MIN) > 0 && smp.compareTo(row) != 0;
        String reading = roundedToTheTenth
                ? " lido como " + result(row, 1) + " (arredondado à décima, ABNT NBR 5891)"
                : "";
        return "SMP " + printedSmp + reading + " → linha " + rowLabel + "; pH em água " + target.getLabel() + " → "
                + result(tabulatedDose, TABLE_SCALE);
    }

    private static String noTillWarning(LimeApplication application) {
        return application.shallowerThanReference() ? NO_TILL_WARNING : null;
    }

    private static String lowBufferWarning(BigDecimal smp) {
        return smp.compareTo(LOW_BUFFER_SMP_THRESHOLD) > 0 ? LOW_BUFFER_WARNING : null;
    }

    /**
     * Linha da Tabela 5.2 para o índice: a décima mais próxima (NBR 5891). A
     * primeira linha do manual é "≤ 4,4", não um limite de validade; acima da
     * última (7,1, já zero) o método não indica calcário e a linha é nula.
     */
    private static BigDecimal tableRow(BigDecimal smp) {
        if (smp.compareTo(SMP_MAX) > 0) {
            return null;
        }
        return smp.max(SMP_MIN).setScale(1, MODE);
    }

    private BigDecimal tabulatedDose(BigDecimal smp, TargetPh target) {
        BigDecimal tableRow = tableRow(smp);
        if (tableRow == null) {
            return BigDecimal.ZERO;
        }
        String key = tableRow.toPlainString();
        BigDecimal[] row = SMP_TABLE.get(key);
        if (row == null) {
            throw new AgroCalculationInputException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "Índice SMP fora da tabela: " + smp);
        }
        return row[target.getColumn()];
    }

    private static Map<String, BigDecimal[]> buildTable() {
        Map<String, BigDecimal[]> t = new LinkedHashMap<>();
        addRow(t, "4.4", "15.0", "21.0", "29.0");
        addRow(t, "4.5", "12.5", "17.3", "24.0");
        addRow(t, "4.6", "10.9", "15.1", "20.0");
        addRow(t, "4.7", "9.6", "13.3", "17.5");
        addRow(t, "4.8", "8.5", "11.9", "15.7");
        addRow(t, "4.9", "7.7", "10.7", "14.2");
        addRow(t, "5.0", "6.6", "9.9", "13.3");
        addRow(t, "5.1", "6.0", "9.1", "12.3");
        addRow(t, "5.2", "5.3", "8.3", "11.3");
        addRow(t, "5.3", "4.8", "7.5", "10.4");
        addRow(t, "5.4", "4.2", "6.8", "9.5");
        addRow(t, "5.5", "3.7", "6.1", "8.6");
        addRow(t, "5.6", "3.2", "5.4", "7.8");
        addRow(t, "5.7", "2.8", "4.8", "7.0");
        addRow(t, "5.8", "2.3", "4.2", "6.3");
        addRow(t, "5.9", "2.0", "3.7", "5.6");
        addRow(t, "6.0", "1.6", "3.2", "4.9");
        addRow(t, "6.1", "1.3", "2.7", "4.3");
        addRow(t, "6.2", "1.0", "2.2", "3.7");
        addRow(t, "6.3", "0.8", "1.8", "3.1");
        addRow(t, "6.4", "0.6", "1.4", "2.6");
        addRow(t, "6.5", "0.4", "1.1", "2.1");
        addRow(t, "6.6", "0.2", "0.8", "1.6");
        addRow(t, "6.7", "0", "0.5", "1.2");
        addRow(t, "6.8", "0", "0.3", "0.8");
        addRow(t, "6.9", "0", "0.2", "0.5");
        addRow(t, "7.0", "0", "0", "0.2");
        addRow(t, "7.1", "0", "0", "0");
        return Map.copyOf(t);
    }

    private static void addRow(Map<String, BigDecimal[]> t, String smp,
            String ph55, String ph60, String ph65) {
        t.put(smp, new BigDecimal[] {
                new BigDecimal(ph55), new BigDecimal(ph60), new BigDecimal(ph65) });
    }
}
